package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Data;

@Data
public class OrderHistoryDTO {
    private Long id;
    private LocalDateTime createdAt;
    private BigDecimal finalAmount;
    private String status;
    private String recipientName;
    
    
    private String firstProductName;
    private String firstProductImage;
    private int totalItems;
}
