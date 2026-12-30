package com.tungnx.hobbystore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import com.tungnx.hobbystore.config.VnPaySettings;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.PaymentAttempt;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.enums.PaymentAttemptStatus;
import com.tungnx.hobbystore.enums.PaymentStatus;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.PaymentAttemptRepository;
import com.tungnx.hobbystore.service.OrderService.PaymentCallbackOutcome;
import com.tungnx.hobbystore.service.OrderService.PaymentCallbackResult;
import com.tungnx.hobbystore.service.OrderService.PaymentPreparation;

@ExtendWith(MockitoExtension.class)
class VnPayServiceTest {

    private static final String SECRET = "vnpay-test-secret";

    @Mock private OrderService orderService;
    @Mock private OrderRepository orderRepository;
    @Mock private PaymentAttemptRepository paymentAttemptRepository;

    private VnPayService vnPayService;
    private Order order;

    @BeforeEach
    void setUp() {
        vnPayService = new VnPayService(
                new VnPaySettings("TEST", SECRET), "https://sandbox.example/pay", "http://localhost/payment-result",
                orderService, orderRepository, paymentAttemptRepository);
        order = new Order();
        order.setId(7L);
        order.setStatus(OrderStatus.PENDING);
        order.setPaymentStatus(PaymentStatus.PENDING);
    }

    @Test
    void signedIpnIsAcknowledgedAndForwardedToIdempotentOrderProcessing() throws Exception {
        Map<String, String> callback = createSignedCallback();
        when(orderService.applyVnpayResult(any()))
                .thenReturn(new PaymentCallbackResult(PaymentCallbackOutcome.PROCESSED, true));

        var response = vnPayService.processIpn(request(callback));

        assertThat(response.responseCode()).isEqualTo("00");
        verify(orderService).applyVnpayResult(any());
    }

    @Test
    void duplicateIpnReceivesTerminalAcknowledgement() throws Exception {
        Map<String, String> callback = createSignedCallback();
        when(orderService.applyVnpayResult(any()))
                .thenReturn(new PaymentCallbackResult(PaymentCallbackOutcome.ALREADY_PROCESSED, true));

        var response = vnPayService.processIpn(request(callback));

        assertThat(response.responseCode()).isEqualTo("02");
    }

    @Test
    void returnUrlOnlyReadsPaymentStateAndDoesNotApplyPayment() throws Exception {
        Map<String, String> callback = createSignedCallback();
        PaymentAttempt attempt = new PaymentAttempt();
        attempt.setOrder(order);
        attempt.setTransactionReference(callback.get("vnp_TxnRef"));
        attempt.setAmount(new BigDecimal("100000"));
        attempt.setStatus(PaymentAttemptStatus.PENDING);
        when(paymentAttemptRepository.findByTransactionReference(callback.get("vnp_TxnRef")))
                .thenReturn(Optional.of(attempt));

        var result = vnPayService.verifyReturn(request(callback));

        assertThat(result.gatewaySuccessful()).isTrue();
        assertThat(result.attemptStatus()).isEqualTo("PENDING");
        verify(orderService, never()).applyVnpayResult(any());
    }

    @Test
    void rejectsReturnWhenSignatureWasTampered() {
        Map<String, String> callback = new HashMap<>();
        callback.put("vnp_TmnCode", "TEST");
        callback.put("vnp_TxnRef", "7_reference");
        callback.put("vnp_Amount", "10000000");
        callback.put("vnp_ResponseCode", "00");
        callback.put("vnp_TransactionStatus", "00");
        callback.put("vnp_SecureHash", "invalid-signature");

        assertThrows(BadRequestException.class, () -> vnPayService.verifyReturn(request(callback)));
    }

    private Map<String, String> createSignedCallback() throws Exception {
        when(orderService.prepareVnpayPayment(7L))
                .thenReturn(new PaymentPreparation(7L, new BigDecimal("100000"), LocalDateTime.now().plusMinutes(30)));
        when(orderRepository.getReferenceById(7L)).thenReturn(order);
        when(paymentAttemptRepository.save(any(PaymentAttempt.class))).thenAnswer(invocation -> {
            PaymentAttempt saved = invocation.getArgument(0);
            saved.setId(11L);
            return saved;
        });
        String paymentUrl = vnPayService.createPaymentSession(7L, "Order 7", "127.0.0.1").paymentUrl();
        Map<String, String> callback = parseQuery(paymentUrl);
        callback.remove("vnp_SecureHash");
        callback.put("vnp_ResponseCode", "00");
        callback.put("vnp_TransactionStatus", "00");
        callback.put("vnp_TransactionNo", "gateway-123");
        callback.put("vnp_SecureHash", sign(callback));
        return callback;
    }

    private MockHttpServletRequest request(Map<String, String> parameters) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        parameters.forEach(request::setParameter);
        return request;
    }

    private Map<String, String> parseQuery(String url) {
        Map<String, String> result = new HashMap<>();
        for (String pair : URI.create(url).getRawQuery().split("&")) {
            String[] parts = pair.split("=", 2);
            result.put(
                    URLDecoder.decode(parts[0], StandardCharsets.US_ASCII),
                    URLDecoder.decode(parts[1], StandardCharsets.US_ASCII));
        }
        return result;
    }

    private String sign(Map<String, String> parameters) throws Exception {
        Map<String, String> unsigned = new HashMap<>(parameters);
        unsigned.remove("vnp_SecureHash");
        ArrayList<String> names = new ArrayList<>(unsigned.keySet());
        Collections.sort(names);
        StringBuilder canonical = new StringBuilder();
        for (String name : names) {
            String value = unsigned.get(name);
            if (value == null || value.isBlank()) continue;
            if (!canonical.isEmpty()) canonical.append('&');
            canonical.append(URLEncoder.encode(name, StandardCharsets.US_ASCII))
                    .append('=')
                    .append(URLEncoder.encode(value, StandardCharsets.US_ASCII));
        }
        Mac mac = Mac.getInstance("HmacSHA512");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        StringBuilder hex = new StringBuilder();
        for (byte value : mac.doFinal(canonical.toString().getBytes(StandardCharsets.UTF_8))) {
            hex.append(String.format("%02x", value & 0xff));
        }
        return hex.toString();
    }
}
