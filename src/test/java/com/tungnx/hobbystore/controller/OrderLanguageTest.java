package com.tungnx.hobbystore.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.OrderItem;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.ProductTranslationKey;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.security.JwtTokenProvider;

import jakarta.persistence.EntityManager;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderLanguageTest {
    @Autowired private MockMvc mvc;
    @Autowired private EntityManager entityManager;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    @Test
    void switchesNamesInOldOrdersWithoutChangingTheSnapshotOrPaymentData() throws Exception {
        User buyer = new User();
        buyer.setUsername("order-language-buyer");
        buyer.setEmail("order-language-buyer@example.invalid");
        buyer.setPassword("{noop}unused");
        entityManager.persist(buyer);
        String auth = "Bearer " + jwtTokenProvider.generateTokenFromUsername(buyer.getUsername());

        Long orderId = createHistoricalOrder(buyer, "BILINGUAL", "Snapshot original", "ガンダム");
        Long untranslatedId = createHistoricalOrder(buyer, "VI-ONLY", "Tên lúc mua", null);
        entityManager.flush();
        entityManager.clear();

        mvc.perform(get("/api/orders/my-orders").param("lang", "ja").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].firstProductName", hasItem("ガンダム")));
        mvc.perform(get("/api/orders/my-orders").param("lang", "vi").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].firstProductName", hasItem("Mô hình Gundam")));
        mvc.perform(get("/api/orders/{id}", orderId).param("lang", "ja").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productName").value("ガンダム"))
                .andExpect(jsonPath("$.items[0].subTotal").value(250000))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"));
        mvc.perform(get("/api/orders/{id}", untranslatedId).param("lang", "ja").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productName").value(nullValue()));
        mvc.perform(get("/api/orders/{id}", orderId).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productName").value("Snapshot original"));
    }

    private Long createHistoricalOrder(User buyer, String sku, String snapshot, String japanese) {
        Product product = new Product();
        product.setSku(sku);
        entityManager.persist(product);
        saveTranslation(product, "vi", "Mô hình Gundam");
        if (japanese != null) saveTranslation(product, "ja", japanese);

        Order order = new Order();
        order.setUser(buyer);
        order.setPaymentMethod("COD");
        order.setFinalAmount(new BigDecimal("250000"));
        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setQuantity(2);
        item.setPriceAtPurchase(new BigDecimal("125000"));
        item.setProductNameSnapshot(snapshot);
        order.getItems().add(item);
        entityManager.persist(order);
        return order.getId();
    }

    private void saveTranslation(Product product, String language, String name) {
        ProductTranslation translation = new ProductTranslation();
        translation.setId(new ProductTranslationKey(product.getId(), language));
        translation.setName(name);
        translation.setProduct(product);
        entityManager.persist(translation);
    }
}
