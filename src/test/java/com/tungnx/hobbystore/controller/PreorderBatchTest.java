package com.tungnx.hobbystore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.ProductStatus;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.RoleRepository;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.security.JwtTokenProvider;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PreorderBatchTest {
    private static final String BATCHES = "/api/admin/preorder-batches";
    private static final String ADMIN_ORDERS = "/api/admin/orders";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private ProductRepository products;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private JwtTokenProvider tokens;

    @Test
    void customersSeeTheirAssignedBatchAndCancelingAnOrderReleasesItsCapacity() throws Exception {
        String admin = login("preorder-admin", "ROLE_ADMIN");
        String buyer = login("preorder-buyer", "ROLE_USER");
        Product preorder = product("PREORDER-TRACKING", ProductStatus.PRE_ORDER);
        Product other = product("PREORDER-OTHER", ProductStatus.PRE_ORDER);
        LocalDate estimatedDay = LocalDate.now().plusDays(12);
        long batch = createBatch(admin, preorder.getSku(), "PO-01", estimatedDay, 2);
        long otherBatch = createBatch(admin, other.getSku(), "PO-01", estimatedDay, 2);
        long initialOrder = buy(buyer, preorder, 2);
        long waiting = buy(buyer, preorder, 1);
        long firstLine = firstLine(admin, initialOrder);
        long secondLine = firstLine(admin, waiting);
        assertThat(products.findById(preorder.getId()).orElseThrow().getStockQuantity()).isEqualTo(7);

        assign(buyer, initialOrder, firstLine, batch).andExpect(status().isForbidden());
        assign(admin, initialOrder, secondLine, batch).andExpect(status().isNotFound());
        assign(admin, initialOrder, firstLine, otherBatch).andExpect(status().isBadRequest());
        assign(admin, initialOrder, firstLine, batch).andExpect(status().isNoContent());
        assign(admin, initialOrder, firstLine, batch).andExpect(status().isNoContent());
        assign(admin, waiting, secondLine, batch).andExpect(status().isBadRequest());

        mvc.perform(put(BATCHES + "/" + batch).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "code", "PO-01", "quantity", 1, "expectedOn", estimatedDay))))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/orders/{id}", initialOrder).header("Authorization", buyer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].preorder").value(true))
                .andExpect(jsonPath("$.items[0].preorderBatch.code").value("PO-01"))
                .andExpect(jsonPath("$.items[0].preorderBatch.expectedOn").value(estimatedDay.toString()))
                .andExpect(jsonPath("$.paymentAmountDue").value(20000))
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"));
        assertThat(products.findById(preorder.getId()).orElseThrow().getStockQuantity()).isEqualTo(7);

        mvc.perform(put("/api/orders/{id}/cancel", initialOrder).header("Authorization", buyer))
                .andExpect(status().isOk());
        assign(admin, waiting, secondLine, batch).andExpect(status().isNoContent());
        mvc.perform(put(BATCHES + "/" + batch).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "code", "PO-01", "quantity", 1, "expectedOn", estimatedDay, "arrivedOn", LocalDate.now()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assigned").value(1));
        mvc.perform(get("/api/orders/{id}", waiting).header("Authorization", buyer))
                .andExpect(jsonPath("$.items[0].preorderBatch.arrivedOn").value(LocalDate.now().toString()));
        mvc.perform(get(BATCHES).header("Authorization", admin).param("sku", preorder.getSku()))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].assigned").value(1));
        assertThat(products.findById(preorder.getId()).orElseThrow().getStockQuantity()).isEqualTo(9);
    }

    @Test
    void aLineBoughtInStockCannotBeAssignedAfterTheCatalogSwitchesToPreorder() throws Exception {
        String admin = login("preorder-conversion-admin", "ROLE_ADMIN");
        String buyer = login("preorder-conversion-buyer", "ROLE_USER");
        Product product = product("PREORDER-CONVERSION", ProductStatus.IN_STOCK);
        long order = buy(buyer, product, 1);
        product.setStatus(ProductStatus.PRE_ORDER);
        long batch = createBatch(admin, product.getSku(), "PO-02", LocalDate.now().plusDays(2), 2);
        assign(admin, order, firstLine(admin, order), batch).andExpect(status().isBadRequest());
        mvc.perform(get("/api/orders/{id}", order).header("Authorization", buyer))
                .andExpect(jsonPath("$.items[0].preorder").value(false));
    }

    private ResultActions assign(String actor, long orderId, long itemId, long batchId) throws Exception {
        return mvc.perform(put(ADMIN_ORDERS + "/{id}/items/{itemId}/preorder-batch", orderId, itemId)
                .header("Authorization", actor).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("batchId", batchId))));
    }

    private long firstLine(String admin, long orderId) throws Exception {
        return body(mvc.perform(get(ADMIN_ORDERS + "/{id}", orderId).header("Authorization", admin))
                .andExpect(status().isOk())).path("items").get(0).path("id").asLong();
    }

    private long createBatch(String admin, String sku, String code, LocalDate estimate, int quantity) throws Exception {
        return body(mvc.perform(post(BATCHES).header("Authorization", admin).param("sku", sku)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
                        Map.of("code", code, "expectedOn", estimate, "quantity", quantity))))
                .andExpect(status().isCreated())).path("id").asLong();
    }

    private long buy(String buyer, Product product, int quantity) throws Exception {
        return body(mvc.perform(post("/api/orders").header("Authorization", buyer).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "recipientName", "Preorder test", "phone", "0900000000", "address", "Test address",
                        "paymentMethod", "VNPAY", "paymentOption", "DEPOSIT",
                        "items", List.of(Map.of("productId", product.getId(), "quantity", quantity))))))
                .andExpect(status().isOk())).path("id").asLong();
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private Product product(String sku, ProductStatus status) {
        Product product = new Product();
        product.setSku(sku);
        product.setStatus(status);
        product.setPriceVnd(new BigDecimal("20000"));
        product.setStockQuantity(10);
        return products.save(product);
    }

    private String login(String username, String role) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.test");
        user.setPassword("{noop}unused");
        user.setRoles(Set.of(roles.findByName(role).orElseThrow()));
        return "Bearer " + tokens.generateTokenFromUsername(users.save(user).getUsername());
    }
}
