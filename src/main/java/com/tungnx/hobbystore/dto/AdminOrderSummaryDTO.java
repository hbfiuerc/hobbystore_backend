package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminOrderSummaryDTO(
        Long id,
        LocalDateTime createdAt,
        BigDecimal finalAmount,
        String status,
        String recipientName,
        String recipientPhone,
        String paymentMethod,
        String paymentStatus,
        String username) {
}
