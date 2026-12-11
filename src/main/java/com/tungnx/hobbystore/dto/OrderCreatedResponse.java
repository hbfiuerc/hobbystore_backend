package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;

public record OrderCreatedResponse(
        Long id,
        String status,
        BigDecimal totalAmount,
        BigDecimal discountAmount,
        BigDecimal finalAmount,
        BigDecimal paymentAmountDue) {
}
