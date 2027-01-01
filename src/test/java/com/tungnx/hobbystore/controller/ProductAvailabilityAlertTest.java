package com.tungnx.hobbystore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.ProductStatus;
import com.tungnx.hobbystore.repository.ProductAvailabilityAlertRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.security.JwtTokenProvider;
import com.tungnx.hobbystore.service.EmailService;
import com.tungnx.hobbystore.service.ProductAvailabilityAlertService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductAvailabilityAlertTest {
    private static final String ALERTS = "/api/product-alerts/{id}";

    @Autowired private MockMvc mvc;
    @Autowired private ProductRepository products;
    @Autowired private ProductAvailabilityAlertRepository alerts;
    @Autowired private UserRepository users;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private ProductAvailabilityAlertService service;
    @MockitoBean private EmailService email;

    @Test
    void sendsOnceWhenPreordersOpenAndRetriesAfterAnEmailProviderFailure() throws Exception {
        User customer = customer("alert-preorder");
        String bearer = bearer(customer);
        Product product = product("ALERT-PREORDER", ProductStatus.COMING_SOON, 3);
        mvc.perform(put(ALERTS, product.getId())).andExpect(status().isUnauthorized());
        for (int i = 0; i < 2; i++) {
            mvc.perform(put(ALERTS, product.getId()).header("Authorization", bearer).param("lang", "ja"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.subscribed").value(true));
        }
        LocalDateTime now = LocalDateTime.now().plusSeconds(1);
        assertThat(alerts.findReadyForDelivery(now, PageRequest.of(0, 10))).isEmpty();

        product.setStatus(ProductStatus.PRE_ORDER);
        var ready = alerts.findReadyForDelivery(now, PageRequest.of(0, 10));
        assertThat(ready).hasSize(1);
        long alertId = ready.getFirst();
        doThrow(new MailSendException("temporary email error")).doNothing().when(email)
                .sendProductAvailability(customer.getEmail(), product.getId(), product.getSku(), true, "ja");
        service.deliver(alertId, now);
        assertThat(alerts.findReadyForDelivery(now.plusMinutes(10), PageRequest.of(0, 10))).isEmpty();
        assertThat(alerts.findReadyForDelivery(now.plusMinutes(31), PageRequest.of(0, 10))).containsExactly(alertId);
        service.deliver(alertId, now.plusMinutes(31));
        service.deliver(alertId, now.plusMinutes(32));
        verify(email, times(2)).sendProductAvailability(customer.getEmail(), product.getId(), product.getSku(), true, "ja");
        mvc.perform(get(ALERTS, product.getId()).header("Authorization", bearer))
                .andExpect(jsonPath("$.subscribed").value(false));
    }

    @Test
    void cancelingAnAlertKeepsOtherCustomersSeparateAndStopsItsEmail() throws Exception {
        User customer = customer("alert-cancel");
        User other = customer("alert-other");
        Product product = product("ALERT-STOCK", ProductStatus.OUT_OF_STOCK, 0);
        mvc.perform(put(ALERTS, product.getId()).header("Authorization", bearer(customer)))
                .andExpect(status().isOk());
        mvc.perform(get(ALERTS, product.getId()).header("Authorization", bearer(other)))
                .andExpect(jsonPath("$.subscribed").value(false));
        mvc.perform(delete(ALERTS, product.getId()).header("Authorization", bearer(other)))
                .andExpect(status().isNoContent());
        mvc.perform(get(ALERTS, product.getId()).header("Authorization", bearer(customer)))
                .andExpect(jsonPath("$.subscribed").value(true));
        mvc.perform(delete(ALERTS, product.getId()).header("Authorization", bearer(customer)))
                .andExpect(status().isNoContent());
        product.setStatus(ProductStatus.IN_STOCK);
        product.setStockQuantity(2);
        assertThat(alerts.findReadyForDelivery(LocalDateTime.now().plusSeconds(1), PageRequest.of(0, 10))).isEmpty();
        mvc.perform(put(ALERTS, product.getId()).header("Authorization", bearer(customer)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(email);
    }

    private User customer(String username) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.test");
        user.setPassword("{noop}unused");
        return users.save(user);
    }

    private String bearer(User user) {
        return "Bearer " + tokens.generateTokenFromUsername(user.getUsername());
    }

    private Product product(String sku, ProductStatus status, int quantity) {
        Product product = new Product();
        product.setSku(sku);
        product.setStatus(status);
        product.setStockQuantity(quantity);
        product.setPriceVnd(new BigDecimal("15000"));
        return products.save(product);
    }
}
