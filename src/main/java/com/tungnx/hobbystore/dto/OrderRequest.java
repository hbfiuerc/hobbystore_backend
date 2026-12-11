package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.util.List; 

import lombok.Data;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Data
public class OrderRequest {
    
    @NotBlank
    private String recipientName;

    @NotBlank
    private String phone;

    @NotBlank
    private String address;
    
    
    @NotBlank
    @Pattern(regexp = "COD|VNPAY|BANK_TRANSFER", flags = Pattern.Flag.CASE_INSENSITIVE)
    private String paymentMethod;
    
    
    private Boolean isPreorder;
    private String paymentOption; 
    
    
    private String couponCode;
    /** @deprecated The server always recalculates this value. */
    @Deprecated
    private BigDecimal discountAmount;
    
    
    private Long userId; 
    private BigDecimal amountPaid;

    
    @Valid
    private List<OrderItemRequest> items;

    @Data
    public static class OrderItemRequest {
        @NotNull
        private Long productId;

        @NotNull
        @Min(1)
        private Integer quantity;
    }
}
