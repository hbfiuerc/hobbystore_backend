package com.tungnx.hobbystore.dto.stats;

public interface OrderStatusStat {
    String getStatus();      // Trạng thái (PENDING, COMPLETED...)
    Long getCount();         // Số lượng đơn
}