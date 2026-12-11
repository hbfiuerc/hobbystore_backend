package com.tungnx.hobbystore.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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

import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.service.OrderService.PaymentPreparation;

@ExtendWith(MockitoExtension.class)
class VnPayServiceTest {

    private static final String SECRET = "vnpay-test-secret";

    @Mock private OrderService orderService;
    @Mock private OrderRepository orderRepository;

    private VnPayService vnPayService;

    @BeforeEach
    void setUp() {
        vnPayService = new VnPayService(
                "TEST", SECRET, "https://sandbox.example/pay", "http://localhost/payment-result",
                orderService, orderRepository);
    }

    @Test
    void acceptsSignedCallbackWithMatchingOrderAndAmount() throws Exception {
        when(orderService.prepareVnpayPayment(eq(7L), anyString()))
                .thenAnswer(invocation -> new PaymentPreparation(
                        7L, invocation.getArgument(1), new BigDecimal("100000")));
        String paymentUrl = vnPayService.createPaymentUrl(7L, "Order 7", "127.0.0.1");
        Map<String, String> callback = parseQuery(paymentUrl);
        callback.remove("vnp_SecureHash");
        callback.put("vnp_ResponseCode", "00");
        callback.put("vnp_TransactionStatus", "00");
        callback.put("vnp_SecureHash", sign(callback));

        Order order = new Order();
        order.setId(7L);
        order.setStatus(OrderStatus.PENDING);
        order.setPaymentTxnRef(callback.get("vnp_TxnRef"));
        order.setPaymentAmountDue(new BigDecimal("100000"));
        when(orderRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(order));

        var result = vnPayService.processReturn(request(callback));

        assertTrue(result.successful());
        verify(orderService).confirmOrderPayment(7L);
    }

    @Test
    void rejectsCallbackWhenSignatureWasTampered() throws Exception {
        Map<String, String> callback = new HashMap<>();
        callback.put("vnp_TmnCode", "TEST");
        callback.put("vnp_TxnRef", "7_reference");
        callback.put("vnp_Amount", "10000000");
        callback.put("vnp_ResponseCode", "00");
        callback.put("vnp_SecureHash", "invalid-signature");

        assertThrows(BadRequestException.class,
                () -> vnPayService.processReturn(request(callback)));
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
