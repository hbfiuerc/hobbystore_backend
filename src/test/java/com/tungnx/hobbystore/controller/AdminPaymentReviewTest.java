package com.tungnx.hobbystore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.PaymentAttempt;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.enums.PaymentAttemptStatus;
import com.tungnx.hobbystore.enums.PaymentStatus;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.PaymentAttemptRepository;
import com.tungnx.hobbystore.repository.RoleRepository;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.security.JwtTokenProvider;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminPaymentReviewTest {
    @Autowired private MockMvc mvc;
    @Autowired private OrderRepository orders;
    @Autowired private PaymentAttemptRepository attempts;
    @Autowired private RoleRepository roles;
    @Autowired private UserRepository users;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private ObjectMapper json;

    @Test
    void queuesRefundReviewsAndOldPendingAttemptsAndAllowsSearch() throws Exception {
        User staff = user("review-staff", "ROLE_STAFF");
        User customer = user("review-customer", "ROLE_USER");
        Order waiting = order(customer, "VNPAY", PaymentStatus.PENDING);
        attempt(waiting, "REVIEW_715400", 11);
        Order recent = order(customer, "VNPAY", PaymentStatus.PENDING);
        attempt(recent, "RECENT_ATTEMPT", 1);
        order(customer, "VNPAY", PaymentStatus.PENDING); // No payment session was started.
        Order refund = order(customer, "VNPAY", PaymentStatus.REFUND_PENDING);
        order(customer, "COD", PaymentStatus.UNPAID);

        String results = "/api/admin/orders/payment-review";
        mvc.perform(get(results).header("Authorization", bearer(staff)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(refund.getId()))
                .andExpect(jsonPath("$.content[1].id").value(waiting.getId()));
        mvc.perform(get(results).header("Authorization", bearer(staff)).param("keyword", "review_715400"))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(waiting.getId()));
        mvc.perform(get(results).header("Authorization", bearer(staff)).param("keyword", "#" + refund.getId()))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(refund.getId()));
        mvc.perform(get(results).header("Authorization", bearer(staff)).param("keyword", "%"))
                .andExpect(jsonPath("$.page.totalElements").value(0));
        mvc.perform(get(results).header("Authorization", bearer(customer)))
                .andExpect(status().isForbidden());
    }

    @Test
    void storesInternalNotesChronologicallyWithTheAuthenticatedAuthorAndKeepsPaymentIntact() throws Exception {
        User admin = user("review-admin", "ROLE_ADMIN");
        User customer = user("note-customer", "ROLE_USER");
        Order refund = order(customer, "VNPAY", PaymentStatus.REFUND_PENDING);
        refund.setPaidAmount(new BigDecimal("715400"));
        String endpoint = "/api/admin/orders/" + refund.getId() + "/payment-review-notes";

        addNote(endpoint, customer, "Not permitted").andExpect(status().isForbidden());
        addNote(endpoint, admin, "  ").andExpect(status().isBadRequest());

        addNote(endpoint, admin, "  Đã kiểm tra mã giao dịch. ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorUsername").value("review-admin"))
                .andExpect(jsonPath("$.message").value("Đã kiểm tra mã giao dịch."))
                .andExpect(jsonPath("$.createdAt").exists());
        addNote(endpoint, admin, "Chờ phản hồi từ VNPay.").andExpect(status().isCreated());
        mvc.perform(get(endpoint).header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].message").value("Chờ phản hồi từ VNPay."))
                .andExpect(jsonPath("$.content[1].message").value("Đã kiểm tra mã giao dịch."));
        mvc.perform(get(endpoint).header("Authorization", bearer(customer)))
                .andExpect(status().isForbidden());
        Order unchanged = orders.findById(refund.getId()).orElseThrow();
        assertThat(unchanged.getPaymentStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        assertThat(unchanged.getPaidAmount()).isEqualByComparingTo("715400");
    }

    private ResultActions addNote(String endpoint, User author, String message) throws Exception {
        return mvc.perform(post(endpoint).header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("message", message))));
    }

    private User user(String username, String role) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.test");
        user.setPassword("{noop}unused");
        user.setRoles(Set.of(roles.findByName(role).orElseThrow()));
        return users.save(user);
    }

    private String bearer(User user) {
        return "Bearer " + tokens.generateTokenFromUsername(user.getUsername());
    }

    private Order order(User user, String method, PaymentStatus status) {
        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING_DEPOSIT);
        order.setPaymentMethod(method);
        order.setPaymentStatus(status);
        order.setPaymentAmountDue(new BigDecimal("715400"));
        order.setFinalAmount(new BigDecimal("1430800"));
        return orders.save(order);
    }

    private void attempt(Order order, String reference, int minutesOld) {
        PaymentAttempt attempt = new PaymentAttempt();
        attempt.setOrder(order);
        attempt.setProvider("VNPAY");
        attempt.setTransactionReference(reference);
        attempt.setAmount(order.getPaymentAmountDue());
        attempt.setStatus(PaymentAttemptStatus.PENDING);
        LocalDateTime createdAt = LocalDateTime.now().minusMinutes(minutesOld);
        attempt.setCreatedAt(createdAt);
        attempt.setExpiresAt(createdAt.plusMinutes(15));
        attempts.save(attempt);
    }
}
