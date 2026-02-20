package com.tungnx.hobbystore.dto;

import lombok.Data;

@Data
public class OrderStatusUpdateDTO {
    private String status; // CONFIRMED, SHIPPING, COMPLETED...
}
