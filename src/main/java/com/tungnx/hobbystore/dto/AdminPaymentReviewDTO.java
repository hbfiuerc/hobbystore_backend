package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.enums.PaymentStatus;

public record AdminPaymentReviewDTO(
        Long id,
        String username,
        LocalDateTime createdAt,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        BigDecimal amountDue,
        BigDecimal paidAmount) {
}
