package com.tungnx.hobbystore.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "coupons")
public class Coupon {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String code;

    // Loại giảm giá: "FIXED" (Giảm tiền mặt) hoặc "PERCENTAGE" (Giảm theo %)
    @Column(name = "discount_type", nullable = false)
    private String discountType;

    // Giá trị giảm
    @Column(name = "discount_value", nullable = false)
    private BigDecimal discountValue;

    // Đơn hàng tối thiểu để được áp dụng
    @Column(name = "min_order_value")
    private BigDecimal minOrderValue;

    
    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    // Giới hạn 
    @Column(name = "usage_limit")
    private Integer usageLimit;

    // Số lượt đã sử dụng
    @Column(name = "used_count")
    private Integer usedCount = 0;
}