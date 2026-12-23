package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentAttemptDTO(
        Long id,
        String provider,
        String transactionReference,
        BigDecimal amount,
        String status,
        String providerTransactionNo,
        String responseCode,
        String transactionStatus,
        String bankCode,
        String cardType,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        LocalDateTime payDate,
        LocalDateTime processedAt) {
}
