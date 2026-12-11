package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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

import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.service.OrderService.PaymentPreparation;

import jakarta.servlet.http.HttpServletRequest;

@Service
public class VnPayService {

    private static final DateTimeFormatter VNPAY_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final String terminalCode;
    private final String hashSecret;
    private final String paymentUrl;
    private final String returnUrl;
    private final OrderService orderService;
    private final OrderRepository orderRepository;

    public VnPayService(
            @Value("${vnpay.tmnCode}") String terminalCode,
            @Value("${vnpay.hashSecret}") String hashSecret,
            @Value("${vnpay.url}") String paymentUrl,
            @Value("${vnpay.returnUrl}") String returnUrl,
            OrderService orderService,
            OrderRepository orderRepository) {
        this.terminalCode = terminalCode;
        this.hashSecret = hashSecret;
        this.paymentUrl = paymentUrl;
        this.returnUrl = returnUrl;
        this.orderService = orderService;
        this.orderRepository = orderRepository;
    }

    public String createPaymentUrl(Long orderId, String orderInfo, String clientIp) {
        requireConfigured();
        String transactionReference = orderId + "_" + System.currentTimeMillis() + "_"
                + UUID.randomUUID().toString().substring(0, 8);
        PaymentPreparation preparation = orderService.prepareVnpayPayment(orderId, transactionReference);

        long amountInVnpayUnits = toVnpayAmount(preparation.amount());
        LocalDateTime now = LocalDateTime.now(VIETNAM_ZONE);
        Map<String, String> parameters = new HashMap<>();
        parameters.put("vnp_Version", "2.1.0");
        parameters.put("vnp_Command", "pay");
        parameters.put("vnp_TmnCode", terminalCode);
        parameters.put("vnp_Amount", Long.toString(amountInVnpayUnits));
        parameters.put("vnp_CurrCode", "VND");
        parameters.put("vnp_TxnRef", transactionReference);
        parameters.put("vnp_OrderInfo", StringUtils.hasText(orderInfo)
                ? orderInfo.trim()
                : "Thanh toan don hang " + orderId);
        parameters.put("vnp_OrderType", "other");
        parameters.put("vnp_Locale", "vn");
        parameters.put("vnp_ReturnUrl", returnUrl);
        parameters.put("vnp_IpAddr", normalizeIp(clientIp));
        parameters.put("vnp_CreateDate", now.format(VNPAY_DATE_FORMAT));
        parameters.put("vnp_ExpireDate", now.plusMinutes(15).format(VNPAY_DATE_FORMAT));

        String hashData = buildCanonicalQuery(parameters);
        return paymentUrl + "?" + hashData + "&vnp_SecureHash=" + hmacSha512(hashSecret, hashData);
    }

    @Transactional
    public PaymentResult processReturn(HttpServletRequest request) {
        requireConfigured();
        Map<String, String> parameters = extractVnpayParameters(request);
        String receivedHash = parameters.remove("vnp_SecureHash");
        parameters.remove("vnp_SecureHashType");

        if (!StringUtils.hasText(receivedHash)) {
            throw new BadRequestException("Phản hồi VNPay không có chữ ký");
        }
        String calculatedHash = hmacSha512(hashSecret, buildCanonicalQuery(parameters));
        if (!constantTimeEquals(receivedHash.toLowerCase(), calculatedHash.toLowerCase())) {
            throw new BadRequestException("Chữ ký VNPay không hợp lệ");
        }
        if (!terminalCode.equals(parameters.get("vnp_TmnCode"))) {
            throw new BadRequestException("Mã merchant VNPay không hợp lệ");
        }

        String transactionReference = parameters.get("vnp_TxnRef");
        Long orderId = parseOrderId(transactionReference);
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new BadRequestException("Không tìm thấy đơn hàng"));
        if (!transactionReference.equals(order.getPaymentTxnRef())) {
            throw new BadRequestException("Mã giao dịch không khớp với đơn hàng");
        }
        String expectedAmount = Long.toString(toVnpayAmount(order.getPaymentAmountDue()));
        if (!expectedAmount.equals(parameters.get("vnp_Amount"))) {
            throw new BadRequestException("Số tiền thanh toán không khớp với đơn hàng");
        }

        boolean successful = "00".equals(parameters.get("vnp_ResponseCode"))
                && (!parameters.containsKey("vnp_TransactionStatus")
                    || "00".equals(parameters.get("vnp_TransactionStatus")));
        if (successful) {
            orderService.confirmOrderPayment(orderId);
            return new PaymentResult(true, "Thanh toán thành công");
        }

        orderService.cancelFailedPayment(orderId);
        return new PaymentResult(false, "Thanh toán thất bại hoặc đã bị hủy");
    }

    private Map<String, String> extractVnpayParameters(HttpServletRequest request) {
        Map<String, String> parameters = new HashMap<>();
        Enumeration<String> names = request.getParameterNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            if (name.startsWith("vnp_")) {
                parameters.put(name, request.getParameter(name));
            }
        }
        return parameters;
    }

    private String buildCanonicalQuery(Map<String, String> parameters) {
        List<String> fieldNames = new ArrayList<>(parameters.keySet());
        Collections.sort(fieldNames);
        StringBuilder canonical = new StringBuilder();
        for (String fieldName : fieldNames) {
            String value = parameters.get(fieldName);
            if (!StringUtils.hasText(value)) {
                continue;
            }
            if (!canonical.isEmpty()) {
                canonical.append('&');
            }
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
            for (byte value : bytes) {
                hex.append(String.format("%02x", value & 0xff));
            }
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

    private Long parseOrderId(String transactionReference) {
        if (!StringUtils.hasText(transactionReference) || !transactionReference.contains("_")) {
            throw new BadRequestException("Mã giao dịch không hợp lệ");
        }
        try {
            return Long.valueOf(transactionReference.substring(0, transactionReference.indexOf('_')));
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Mã giao dịch không hợp lệ");
        }
    }

    private String normalizeIp(String clientIp) {
        if (!StringUtils.hasText(clientIp)) {
            return "127.0.0.1";
        }
        int comma = clientIp.indexOf(',');
        return (comma >= 0 ? clientIp.substring(0, comma) : clientIp).trim();
    }

    private void requireConfigured() {
        if (!StringUtils.hasText(terminalCode) || !StringUtils.hasText(hashSecret)) {
            throw new IllegalStateException("VNPAY_TMN_CODE và VNPAY_HASH_SECRET chưa được cấu hình");
        }
    }

    public record PaymentResult(boolean successful, String message) {
    }
}
