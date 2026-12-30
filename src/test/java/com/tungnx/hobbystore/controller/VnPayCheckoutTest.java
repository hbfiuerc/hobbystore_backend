package com.tungnx.hobbystore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tungnx.hobbystore.config.VnPaySettings;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.security.JwtTokenProvider;
import com.tungnx.hobbystore.service.EmailService;

import jakarta.persistence.EntityManager;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class VnPayCheckoutTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private UserRepository userRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private VnPaySettings settings;
    @Autowired private EntityManager entityManager;
    @MockitoBean private EmailService emailService;

    @Test
    void onlyTheIpnConfirmsThePaymentAndDuplicateDeliveryDoesNotAddMoney() throws Exception {
        User buyer = new User();
        buyer.setUsername("vnpay-test-buyer");
        buyer.setEmail("vnpay-test-buyer@example.invalid");
        buyer.setPassword("{noop}unused");
        userRepository.save(buyer);
        String bearer = "Bearer " + jwtTokenProvider.generateTokenFromUsername(buyer.getUsername());

        Product product = new Product();
        product.setSku("VNPAY-TEST");
        product.setPriceVnd(new BigDecimal("5000"));
        product.setStockQuantity(3);
        productRepository.save(product);

        mvc.perform(get("/api/payment/vnpay/availability").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true));

        JsonNode order = mapper.readTree(mvc.perform(post("/api/orders")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientName":"Test Buyer","phone":"0900000000","address":"Test address",
                                 "paymentMethod":"VNPAY","items":[{"productId":%d,"quantity":1}]}
                                """.formatted(product.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"))
                .andReturn().getResponse().getContentAsString());
        long orderId = order.path("id").asLong();

        JsonNode session = mapper.readTree(mvc.perform(post("/api/payment/vnpay/create")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":" + orderId + "}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        String paymentUrl = session.path("paymentUrl").asText();
        assertThat(URLDecoder.decode(paymentUrl, StandardCharsets.US_ASCII)).contains("vnp_Amount=500000&");

        Map<String, String> callback = new TreeMap<>(Map.of(
                "vnp_TmnCode", settings.terminalCode(),
                "vnp_TxnRef", session.path("transactionReference").asText(),
                "vnp_Amount", "500000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "12345"));
        String canonical = callback.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII))
                .collect(Collectors.joining("&"));
        Mac signer = Mac.getInstance("HmacSHA512");
        signer.init(new SecretKeySpec(settings.hashSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        callback.put("vnp_SecureHash", HexFormat.of().formatHex(signer.doFinal(canonical.getBytes(StandardCharsets.UTF_8))));

        mvc.perform(callbackRequest("/api/payment/vnpay-return", callback))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gatewaySuccessful").value(true))
                .andExpect(jsonPath("$.orderPaymentStatus").value("PENDING"));
        mvc.perform(callbackRequest("/api/payment/vnpay-ipn", callback))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode").value("00"));
        entityManager.flush();
        entityManager.clear();
        mvc.perform(callbackRequest("/api/payment/vnpay-ipn", callback))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode").value("02"));
        mvc.perform(callbackRequest("/api/payment/vnpay-return", callback))
                .andExpect(jsonPath("$.attemptStatus").value("SUCCEEDED"))
                .andExpect(jsonPath("$.orderPaymentStatus").value("PAID"));
        mvc.perform(get("/api/payment/orders/{id}/status", orderId).header("Authorization", bearer))
                .andExpect(jsonPath("$.orderStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.paidAmount").value(5000));
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(2);
    }

    private MockHttpServletRequestBuilder callbackRequest(String path, Map<String, String> parameters) {
        MockHttpServletRequestBuilder request = get(path);
        parameters.forEach(request::param);
        return request;
    }
}
