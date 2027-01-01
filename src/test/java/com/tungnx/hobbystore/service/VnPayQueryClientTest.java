package com.tungnx.hobbystore.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.tungnx.hobbystore.config.VnPaySettings;
import com.tungnx.hobbystore.entity.PaymentAttempt;

class VnPayQueryClientTest {
    private final VnPaySettings settings = new VnPaySettings("SANDBOX1", "test-query-secret");

    @Test
    void usesTheOriginalCreateDateAndRequiresAValidSignedPaymentForTheSameReferenceAndAmount() throws Exception {
        ObjectMapper json = new ObjectMapper();
        var request = new AtomicReference<JsonNode>();
        var response = new AtomicReference<Map<String, String>>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/transaction", exchange -> {
            request.set(json.readTree(exchange.getRequestBody()));
            byte[] body = json.writeValueAsBytes(response.get());
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        try {
            var client = new VnPayQueryClient(settings,
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/transaction"), "127.0.0.1");
            PaymentAttempt attempt = new PaymentAttempt();
            attempt.setTransactionReference("ORDER1");
            attempt.setAmount(new BigDecimal("715400"));
            attempt.setPaymentUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html"
                    + "?vnp_TmnCode=SANDBOX1&vnp_CreateDate=20270101082800");

            response.set(paidResponse("ORDER1", "71540000"));
            assertThat(client.lookup(attempt).payment().amount()).isEqualByComparingTo("715400");
            JsonNode sent = request.get();
            assertThat(sent.path("vnp_TransactionDate").asText()).isEqualTo("20270101082800");
            assertThat(sent.path("vnp_SecureHash").asText()).isEqualTo(settings.sign(List.of(
                    "vnp_RequestId", "vnp_Version", "vnp_Command", "vnp_TmnCode", "vnp_TxnRef",
                    "vnp_TransactionDate", "vnp_CreateDate", "vnp_IpAddr", "vnp_OrderInfo")
                    .stream().map(name -> sent.path(name).asText()).collect(Collectors.joining("|"))));

            response.set(paidResponse("ORDER2", "71540000"));
            assertThat(client.lookup(attempt).definitive()).isFalse();
            response.set(paidResponse("ORDER1", "143080000"));
            assertThat(client.lookup(attempt).payment()).isNull();
            response.set(paidResponse("ORDER1", "71540000"));
            response.get().put("vnp_SecureHash", "0".repeat(128));
            assertThat(client.lookup(attempt).definitive()).isFalse();
            response.set(Map.of("vnp_ResponseCode", "99", "vnp_Message", "Unexpected error"));
            assertThat(client.lookup(attempt).definitive()).isFalse();
        } finally {
            server.stop(0);
        }
    }

    private Map<String, String> paidResponse(String reference, String amount) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("vnp_ResponseId", "1");
        body.put("vnp_Command", "querydr");
        body.put("vnp_ResponseCode", "00");
        body.put("vnp_Message", "Query Success");
        body.put("vnp_TmnCode", "SANDBOX1");
        body.put("vnp_TxnRef", reference);
        body.put("vnp_Amount", amount);
        body.put("vnp_BankCode", "NCB");
        body.put("vnp_PayDate", "20270101082900");
        body.put("vnp_TransactionNo", "12345");
        body.put("vnp_TransactionType", "01");
        body.put("vnp_TransactionStatus", "00");
        body.put("vnp_OrderInfo", "Thanh toan don hang");
        body.put("vnp_SecureHash", settings.sign(String.join("|", body.values()) + "||"));
        return body;
    }
}
