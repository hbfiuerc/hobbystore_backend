package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Data;

@Data
public class OrderDetailDTO {
    private Long id;
    private LocalDateTime createdAt;
    private String status;
    private String deliveryRefusalReason;
    private LocalDateTime deliveryRefusedAt;
    private BigDecimal paidAmount;
    private BigDecimal remainingAmount;
    private String paymentStatus;
    private BigDecimal paymentAmountDue;
    private LocalDateTime paymentCompletedAt;
    private LocalDateTime reservationExpiresAt;
    private boolean canRetryPayment;
    private String couponCode;
    private BigDecimal discountAmount;
    
    private String recipientName;
    private String recipientPhone;
    private String shippingAddress;
    
    private String paymentMethod;
    private BigDecimal totalAmount;   
    private BigDecimal shippingFee;   
    private BigDecimal finalAmount;   
    
    private List<OrderItemDetailDTO> items;

    @Data
    public static class OrderItemDetailDTO {
        private Long id;
        private Long productId;
        private String productSku;
        private String productName;       
        private String productImage;      
        private Integer quantity;
        private BigDecimal price;         
        private BigDecimal subTotal;      
        private boolean preorder;
        private PreorderTrackingDTO preorderBatch;
    }
}
