package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.util.List; 

import lombok.Data;

@Data
public class OrderRequest {
    
    private String recipientName;
    private String phone;
    private String address;
    
    
    private String paymentMethod; 
    
    
    private Boolean isPreorder;
    private String paymentOption; 
    
    
    private String couponCode;
    private BigDecimal discountAmount; 
    
    
    private Long userId; 
    private BigDecimal amountPaid;

    
    private List<OrderItemRequest> items;

    @Data
    public static class OrderItemRequest {
        private Long productId;
        private Integer quantity;
    }
}