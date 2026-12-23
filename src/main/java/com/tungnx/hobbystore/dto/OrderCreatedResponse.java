package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderCreatedResponse(
        Long id,
        String status,
        BigDecimal totalAmount,
        BigDecimal discountAmount,
        BigDecimal finalAmount,
        BigDecimal paymentAmountDue,
        String paymentStatus,
        LocalDateTime reservationExpiresAt) {
}
