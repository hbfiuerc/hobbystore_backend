package com.tungnx.hobbystore.dto;

import java.util.List;

import lombok.Data;

@Data
public class OrderRequest {
    private Long userId;
    private String recipientName;
    private String phone;
    private String address;
    private String paymentMethod;
    private List<OrderItemRequest> items;

    @Data
    public static class OrderItemRequest {
        private Long productId;
        private Integer quantity;
    }
}
