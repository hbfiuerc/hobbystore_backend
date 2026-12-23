package com.tungnx.hobbystore.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AdminUserDTO(
        Long id,
        String username,
        String fullName,
        String email,
        String phoneNumber,
        Boolean enabled,
        String avatarUrl,
        List<String> roles,
        long deliveryRefusalCount,
        String riskLevel,
        String lockReason,
        LocalDateTime lockedAt) {
}
