package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.tungnx.hobbystore.config.VnPaySettings;
import com.tungnx.hobbystore.entity.PaymentAttempt;
import com.tungnx.hobbystore.service.OrderService.PaymentCallbackData;

@Component
public class VnPayQueryClient {

    private static final Logger log = LoggerFactory.getLogger(VnPayQueryClient.class);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("uuuuMMddHHmmss");
    private static final ZoneId GATEWAY_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String QUERY_COMMAND = "querydr";
    private static final List<String> RESPONSE_FIELDS = List.of(
            "vnp_ResponseId", "vnp_Command", "vnp_ResponseCode", "vnp_Message", "vnp_TmnCode", "vnp_TxnRef",
            "vnp_Amount", "vnp_BankCode", "vnp_PayDate", "vnp_TransactionNo", "vnp_TransactionType",
            "vnp_TransactionStatus", "vnp_OrderInfo");

    private final VnPaySettings settings;
    private final URI endpoint;
    private final String serverIp;
    private final RestClient http;

    public VnPayQueryClient(
            VnPaySettings settings,
            @Value("${vnpay.queryUrl}") URI endpoint,
            @Value("${vnpay.queryIp}") String serverIp) {
        this.settings = settings;
        this.endpoint = endpoint;
        this.serverIp = serverIp;
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(3));
        requests.setReadTimeout(Duration.ofSeconds(4));
        this.http = RestClient.builder().requestFactory(requests).build();
    }

    public Lookup lookup(PaymentAttempt attempt) {
        if (!settings.isConfigured() || attempt.getPaymentUrl() == null) return Lookup.unavailable();
        try {
            // The date in the original payment URL is the merchant-supplied transaction date.
            var original = UriComponentsBuilder.fromUriString(attempt.getPaymentUrl()).build().getQueryParams();
            String transactionDate = original.getFirst("vnp_CreateDate");
            if (!settings.terminalCode().equals(original.getFirst("vnp_TmnCode")) || transactionDate == null) {
                return Lookup.unavailable();
            }
            LocalDateTime.parse(transactionDate, DATE_FORMAT);
            JsonNode response = http.post().uri(endpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(queryParameters(attempt.getTransactionReference(), transactionDate))
                    .retrieve().body(JsonNode.class);
            return resolve(attempt, response);
        } catch (RestClientException | IllegalArgumentException | java.time.DateTimeException ex) {
            log.warn("VNPay QueryDR unavailable ({})", ex.getClass().getSimpleName());
            return Lookup.unavailable();
        }
    }

    private Map<String, String> queryParameters(String reference, String transactionDate) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("vnp_RequestId", UUID.randomUUID().toString().replace("-", ""));
        query.put("vnp_Version", "2.1.0");
        query.put("vnp_Command", QUERY_COMMAND);
        query.put("vnp_TmnCode", settings.terminalCode());
        query.put("vnp_TxnRef", reference);
        query.put("vnp_TransactionDate", transactionDate);
        query.put("vnp_CreateDate", LocalDateTime.now(GATEWAY_ZONE).format(DATE_FORMAT));
        query.put("vnp_IpAddr", serverIp);
        query.put("vnp_OrderInfo", "Kiem tra ket qua thanh toan");
        query.put("vnp_SecureHash", settings.sign(String.join("|", query.values())));
        return query;
    }

    private Lookup resolve(PaymentAttempt attempt, JsonNode response) {
        if (response == null) return Lookup.unavailable();
        String responseCode = field(response, "vnp_ResponseCode");
        if ("91".equals(responseCode)) return Lookup.unpaid();
        if (!"00".equals(responseCode)) {
            log.warn("VNPay QueryDR did not return a transaction (code {})",
                    responseCode.matches("\\d{2}") ? responseCode : "unknown");
            return Lookup.unavailable();
        }

        String reference = field(response, "vnp_TxnRef");
        String command = field(response, "vnp_Command");
        if (!verifyResponse(response)
                || (!command.isEmpty() && !QUERY_COMMAND.equals(command))
                || !settings.terminalCode().equals(field(response, "vnp_TmnCode"))
                || !attempt.getTransactionReference().equals(reference)) {
            log.warn("VNPay QueryDR response could not be authenticated or matched to its request");
            return Lookup.unavailable();
        }

        String transactionStatus = field(response, "vnp_TransactionStatus");
        if ("01".equals(transactionStatus) || "02".equals(transactionStatus)) return Lookup.unpaid();
        if (!"00".equals(transactionStatus) || !"01".equals(field(response, "vnp_TransactionType"))) {
            return Lookup.unavailable();
        }

        BigDecimal amount = new BigDecimal(field(response, "vnp_Amount")).movePointLeft(2);
        String transactionNo = field(response, "vnp_TransactionNo");
        if (attempt.getAmount().compareTo(amount) != 0 || !transactionNo.matches("[1-9]\\d{0,19}")) {
            log.warn("VNPay QueryDR response contained an invalid transaction number or amount");
            return Lookup.unavailable();
        }
        LocalDateTime paidAt = LocalDateTime.parse(field(response, "vnp_PayDate"), DATE_FORMAT);
        return new Lookup(true, new PaymentCallbackData(reference, amount, true, transactionNo, responseCode,
                transactionStatus, field(response, "vnp_BankCode"), null, paidAt));
    }

    private boolean verifyResponse(JsonNode response) {
        String signed = RESPONSE_FIELDS.stream().map(name -> field(response, name))
                .collect(Collectors.joining("|"));
        String signature = field(response, "vnp_SecureHash");
        if (settings.verifies(signed + "|" + field(response, "vnp_PromotionCode")
                + "|" + field(response, "vnp_PromotionAmount"), signature)) return true;
        // The published 2.1.0 format without promotion fields is still supported.
        return !response.hasNonNull("vnp_PromotionCode") && !response.hasNonNull("vnp_PromotionAmount")
                && settings.verifies(signed, signature);
    }

    private String field(JsonNode response, String name) {
        return response.path(name).asText("");
    }

    public record Lookup(boolean definitive, PaymentCallbackData payment) {
        static Lookup unavailable() { return new Lookup(false, null); }
        static Lookup unpaid() { return new Lookup(true, null); }
    }
}
