package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tungnx.hobbystore.entity.PaymentAttempt;
import com.tungnx.hobbystore.enums.PaymentAttemptStatus;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.PaymentAttemptRepository;
import com.tungnx.hobbystore.service.OrderService.OrderPaymentStatus;
import com.tungnx.hobbystore.service.OrderService.PaymentCallbackData;
import com.tungnx.hobbystore.service.OrderService.PaymentCallbackOutcome;
import com.tungnx.hobbystore.service.OrderService.PaymentCallbackResult;
import com.tungnx.hobbystore.service.OrderService.PaymentPreparation;

import jakarta.servlet.http.HttpServletRequest;

@Service
public class VnPayService {

    private static final DateTimeFormatter VNPAY_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final long PAYMENT_URL_MINUTES = 15;

    private final String terminalCode;
    private final String hashSecret;
    private final String paymentUrl;
    private final String returnUrl;
    private final OrderService orderService;
    private final OrderRepository orderRepository;
    private final PaymentAttemptRepository paymentAttemptRepository;

    public VnPayService(
            @Value("${vnpay.tmnCode}") String terminalCode,
            @Value("${vnpay.hashSecret}") String hashSecret,
            @Value("${vnpay.url}") String paymentUrl,
            @Value("${vnpay.returnUrl}") String returnUrl,
            OrderService orderService,
            OrderRepository orderRepository,
            PaymentAttemptRepository paymentAttemptRepository) {
        this.terminalCode = terminalCode;
        this.hashSecret = hashSecret;
        this.paymentUrl = paymentUrl;
        this.returnUrl = returnUrl;
        this.orderService = orderService;
        this.orderRepository = orderRepository;
        this.paymentAttemptRepository = paymentAttemptRepository;
    }

    @Transactional
    public PaymentSession createPaymentSession(Long orderId, String orderInfo, String clientIp) {
        requireConfigured();
        PaymentPreparation preparation = orderService.prepareVnpayPayment(orderId);
        LocalDateTime now = LocalDateTime.now(VIETNAM_ZONE);

        PaymentAttempt activeAttempt = paymentAttemptRepository
                .findFirstByOrderIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        orderId, PaymentAttemptStatus.PENDING, now)
                .orElse(null);
        if (activeAttempt != null && StringUtils.hasText(activeAttempt.getPaymentUrl())) {
            return toSession(activeAttempt);
        }

        paymentAttemptRepository.findByOrderIdAndStatus(orderId, PaymentAttemptStatus.PENDING)
                .forEach(attempt -> {
                    attempt.setStatus(PaymentAttemptStatus.EXPIRED);
                    attempt.setProcessedAt(now);
                });

        String transactionReference = newTransactionReference(orderId);
        LocalDateTime expiresAt = min(now.plusMinutes(PAYMENT_URL_MINUTES), preparation.reservationExpiresAt());
        PaymentAttempt attempt = new PaymentAttempt();
        attempt.setOrder(orderRepository.getReferenceById(orderId));
        attempt.setProvider("VNPAY");
        attempt.setTransactionReference(transactionReference);
        attempt.setAmount(preparation.amount());
        attempt.setStatus(PaymentAttemptStatus.PENDING);
        attempt.setExpiresAt(expiresAt);

        Map<String, String> parameters = paymentParameters(
                preparation, transactionReference, orderInfo, clientIp, now, expiresAt);
        String hashData = buildCanonicalQuery(parameters);
        String generatedUrl = paymentUrl + "?" + hashData + "&vnp_SecureHash="
                + hmacSha512(hashSecret, hashData);
        attempt.setPaymentUrl(generatedUrl);
        paymentAttemptRepository.save(attempt);
        return toSession(attempt);
    }

    @Transactional(readOnly = true)
    public PaymentReturnResult verifyReturn(HttpServletRequest request) {
        VerifiedCallback callback = verifyCallback(request);
        PaymentAttempt attempt = paymentAttemptRepository
                .findByTransactionReference(callback.transactionReference())
                .orElseThrow(() -> new BadRequestException("Không tìm thấy lần thanh toán"));
        if (attempt.getAmount().compareTo(callback.amount()) != 0) {
            throw new BadRequestException("Số tiền thanh toán không khớp với đơn hàng");
        }
        return new PaymentReturnResult(
                attempt.getOrder().getId(),
                attempt.getTransactionReference(),
                attempt.getStatus().name(),
                attempt.getOrder().getPaymentStatus() == null
                        ? "PENDING"
                        : attempt.getOrder().getPaymentStatus().name(),
                callback.successful(),
                gatewayMessage(callback.responseCode()));
    }

    public IpnResponse processIpn(HttpServletRequest request) {
        try {
            VerifiedCallback callback = verifyCallback(request);
            PaymentCallbackResult result = orderService.applyVnpayResult(callback.toPaymentCallbackData());
            if (result.outcome() == PaymentCallbackOutcome.NOT_FOUND) {
                return new IpnResponse("01", "Order not found");
            }
            if (result.outcome() == PaymentCallbackOutcome.AMOUNT_MISMATCH) {
                return new IpnResponse("04", "Invalid amount");
            }
            if (result.outcome() == PaymentCallbackOutcome.ALREADY_PROCESSED) {
                return new IpnResponse("02", "Order already confirmed");
            }
            return new IpnResponse("00", "Confirm success");
        } catch (VnPayValidationException ex) {
            return new IpnResponse(ex.responseCode(), ex.getMessage());
        } catch (RuntimeException ex) {
            return new IpnResponse("99", "Unknown error");
        }
    }

    public OrderPaymentStatus getOrderPaymentStatus(Long orderId) {
        return orderService.getMyOrderPaymentStatus(orderId);
    }

    private VerifiedCallback verifyCallback(HttpServletRequest request) {
        requireConfigured();
        Map<String, String> parameters = extractVnpayParameters(request);
        String receivedHash = parameters.remove("vnp_SecureHash");
        parameters.remove("vnp_SecureHashType");

        if (!StringUtils.hasText(receivedHash)) {
            throw new VnPayValidationException("97", "Invalid checksum");
        }
        String calculatedHash = hmacSha512(hashSecret, buildCanonicalQuery(parameters));
        if (!constantTimeEquals(receivedHash.toLowerCase(), calculatedHash.toLowerCase())) {
            throw new VnPayValidationException("97", "Invalid checksum");
        }
        if (!terminalCode.equals(parameters.get("vnp_TmnCode"))) {
            throw new VnPayValidationException("99", "Invalid merchant");
        }

        String transactionReference = parameters.get("vnp_TxnRef");
        if (!StringUtils.hasText(transactionReference)) {
            throw new VnPayValidationException("99", "Invalid transaction reference");
        }
        BigDecimal amount = fromVnpayAmount(parameters.get("vnp_Amount"));
        String responseCode = parameters.get("vnp_ResponseCode");
        String transactionStatus = parameters.get("vnp_TransactionStatus");
        boolean successful = "00".equals(responseCode) && "00".equals(transactionStatus);
        return new VerifiedCallback(
                transactionReference,
                amount,
                successful,
                parameters.get("vnp_TransactionNo"),
                responseCode,
                transactionStatus,
                parameters.get("vnp_BankCode"),
                parameters.get("vnp_CardType"),
                parsePayDate(parameters.get("vnp_PayDate")));
    }

    private Map<String, String> paymentParameters(
            PaymentPreparation preparation,
            String transactionReference,
            String orderInfo,
            String clientIp,
            LocalDateTime now,
            LocalDateTime expiresAt) {
        Map<String, String> parameters = new HashMap<>();
        parameters.put("vnp_Version", "2.1.0");
        parameters.put("vnp_Command", "pay");
        parameters.put("vnp_TmnCode", terminalCode);
        parameters.put("vnp_Amount", Long.toString(toVnpayAmount(preparation.amount())));
        parameters.put("vnp_CurrCode", "VND");
        parameters.put("vnp_TxnRef", transactionReference);
        parameters.put("vnp_OrderInfo", StringUtils.hasText(orderInfo)
                ? orderInfo.trim()
                : "Thanh toan don hang " + preparation.orderId());
        parameters.put("vnp_OrderType", "other");
        parameters.put("vnp_Locale", "vn");
        parameters.put("vnp_ReturnUrl", returnUrl);
        parameters.put("vnp_IpAddr", normalizeIp(clientIp));
        parameters.put("vnp_CreateDate", now.format(VNPAY_DATE_FORMAT));
        parameters.put("vnp_ExpireDate", expiresAt.format(VNPAY_DATE_FORMAT));
        return parameters;
    }

    private Map<String, String> extractVnpayParameters(HttpServletRequest request) {
        Map<String, String> parameters = new HashMap<>();
        Enumeration<String> names = request.getParameterNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            if (name.startsWith("vnp_")) parameters.put(name, request.getParameter(name));
        }
        return parameters;
    }

    private String buildCanonicalQuery(Map<String, String> parameters) {
        List<String> fieldNames = new ArrayList<>(parameters.keySet());
        Collections.sort(fieldNames);
        StringBuilder canonical = new StringBuilder();
        for (String fieldName : fieldNames) {
            String value = parameters.get(fieldName);
            if (!StringUtils.hasText(value)) continue;
            if (!canonical.isEmpty()) canonical.append('&');
            canonical.append(urlEncode(fieldName)).append('=').append(urlEncode(value));
        }
        return canonical.toString();
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.US_ASCII);
    }

    private String hmacSha512(String key, String data) {
        try {
            Mac hmac = Mac.getInstance("HmacSHA512");
            hmac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] bytes = hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte value : bytes) hex.append(String.format("%02x", value & 0xff));
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể ký dữ liệu VNPay", ex);
        }
    }

    private boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(
                left.getBytes(StandardCharsets.US_ASCII),
                right.getBytes(StandardCharsets.US_ASCII));
    }

    private long toVnpayAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("Số tiền thanh toán không hợp lệ");
        }
        try {
            return amount.setScale(0, RoundingMode.UNNECESSARY)
                    .multiply(new BigDecimal("100"))
                    .longValueExact();
        } catch (ArithmeticException ex) {
            throw new BadRequestException("Số tiền thanh toán không hợp lệ");
        }
    }

    private BigDecimal fromVnpayAmount(String rawAmount) {
        try {
            BigDecimal amount = new BigDecimal(rawAmount)
                    .divide(new BigDecimal("100"), 2, RoundingMode.UNNECESSARY);
            if (amount.signum() <= 0) throw new ArithmeticException();
            return amount;
        } catch (RuntimeException ex) {
            throw new VnPayValidationException("04", "Invalid amount");
        }
    }

    private LocalDateTime parsePayDate(String value) {
        if (!StringUtils.hasText(value)) return null;
        try {
            return LocalDateTime.parse(value, VNPAY_DATE_FORMAT);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private String newTransactionReference(Long orderId) {
        return orderId + "_" + System.currentTimeMillis() + "_"
                + UUID.randomUUID().toString().substring(0, 8);
    }

    private LocalDateTime min(LocalDateTime first, LocalDateTime second) {
        return first.isBefore(second) ? first : second;
    }

    private String normalizeIp(String clientIp) {
        if (!StringUtils.hasText(clientIp)) return "127.0.0.1";
        int comma = clientIp.indexOf(',');
        return (comma >= 0 ? clientIp.substring(0, comma) : clientIp).trim();
    }

    private String gatewayMessage(String responseCode) {
        if ("00".equals(responseCode)) return "VNPay đã ghi nhận giao dịch thành công";
        if ("24".equals(responseCode)) return "Bạn đã hủy giao dịch";
        if ("11".equals(responseCode)) return "Giao dịch đã hết thời gian thanh toán";
        if ("51".equals(responseCode)) return "Tài khoản không đủ số dư";
        return "VNPay chưa ghi nhận giao dịch thành công (mã " + responseCode + ")";
    }

    private PaymentSession toSession(PaymentAttempt attempt) {
        return new PaymentSession(
                attempt.getOrder().getId(),
                attempt.getTransactionReference(),
                attempt.getPaymentUrl(),
                attempt.getAmount(),
                attempt.getExpiresAt());
    }

    private void requireConfigured() {
        if (!StringUtils.hasText(terminalCode) || !StringUtils.hasText(hashSecret)) {
            throw new IllegalStateException("VNPAY_TMN_CODE và VNPAY_HASH_SECRET chưa được cấu hình");
        }
    }

    public record PaymentSession(
            Long orderId,
            String transactionReference,
            String paymentUrl,
            BigDecimal amount,
            LocalDateTime expiresAt) {
    }

    public record PaymentReturnResult(
            Long orderId,
            String transactionReference,
            String attemptStatus,
            String orderPaymentStatus,
            boolean gatewaySuccessful,
            String message) {
    }

    public record IpnResponse(
            @JsonProperty("RspCode") String responseCode,
            @JsonProperty("Message") String message) {
    }

    private record VerifiedCallback(
            String transactionReference,
            BigDecimal amount,
            boolean successful,
            String providerTransactionNo,
            String responseCode,
            String transactionStatus,
            String bankCode,
            String cardType,
            LocalDateTime payDate) {

        PaymentCallbackData toPaymentCallbackData() {
            return new PaymentCallbackData(
                    transactionReference, amount, successful, providerTransactionNo,
                    responseCode, transactionStatus, bankCode, cardType, payDate);
        }
    }

    private static class VnPayValidationException extends BadRequestException {
        private final String responseCode;

        VnPayValidationException(String responseCode, String message) {
            super(message);
            this.responseCode = responseCode;
        }

        String responseCode() {
            return responseCode;
        }
    }
}
