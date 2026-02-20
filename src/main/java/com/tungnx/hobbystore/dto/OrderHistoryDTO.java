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
    
    // Thông tin sản phẩm đại diện (để hiển thị "Gundam Aerial và 3 sản phẩm khác")
    private String firstProductName;
    private String firstProductImage;
    private int totalItems;
}
