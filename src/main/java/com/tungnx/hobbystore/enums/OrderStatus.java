package com.tungnx.hobbystore.enums;

public enum OrderStatus {
    PENDING,
    CONFIRMED,
    PURCHASING_JP,
    SHIPPING_JP_VN,
    WAREHOUSE_VN,
    SHIPPING_USER,
    DELIVERY_REFUSED,
    COMPLETED,
    CANCELLED,
    PENDING_DEPOSIT, // Chờ cọc 
    DEPOSITED,       // Đã cọc
    READY_TO_SHIP
}
