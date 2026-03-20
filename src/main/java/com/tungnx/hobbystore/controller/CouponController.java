package com.tungnx.hobbystore.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.entity.Coupon;
import com.tungnx.hobbystore.repository.CouponRepository;

@RestController
@RequestMapping("/api/coupons")
public class CouponController {

    @Autowired
    private CouponRepository couponRepository;

    @PostMapping("/validate")
    public ResponseEntity<?> validateCoupon(@RequestBody Map<String, Object> payload) {
        String code = payload.get("code").toString().trim().toUpperCase();
        BigDecimal orderValue = new BigDecimal(payload.get("orderValue").toString());

        Optional<Coupon> couponOpt = couponRepository.findByCode(code);

        if (couponOpt.isEmpty()) {
            return ResponseEntity.badRequest().body("Mã giảm giá không tồn tại!");
        }

        Coupon coupon = couponOpt.get();

        // Kiểm tra Thời hạn
        LocalDateTime now = LocalDateTime.now();
        if (coupon.getStartDate() != null && now.isBefore(coupon.getStartDate())) {
            return ResponseEntity.badRequest().body("Mã giảm giá chưa đến thời gian sử dụng!");
        }
        if (coupon.getEndDate() != null && now.isAfter(coupon.getEndDate())) {
            return ResponseEntity.badRequest().body("Mã giảm giá đã hết hạn!");
        }

        // Kiểm tra Số lượng dùng
        if (coupon.getUsageLimit() != null && coupon.getUsedCount() >= coupon.getUsageLimit()) {
            return ResponseEntity.badRequest().body("Mã giảm giá đã hết lượt sử dụng!");
        }

        // Kiểm tra Giá trị đơn hàng tối thiểu
        if (coupon.getMinOrderValue() != null && orderValue.compareTo(coupon.getMinOrderValue()) < 0) {
            return ResponseEntity.badRequest().body("Đơn hàng chưa đạt giá trị tối thiểu để dùng mã này!");
        }

        // Tính toán số tiền được giảm
        BigDecimal discountAmount = BigDecimal.ZERO;
        if ("FIXED".equalsIgnoreCase(coupon.getDiscountType())) {
            discountAmount = coupon.getDiscountValue();
        } else if ("PERCENTAGE".equalsIgnoreCase(coupon.getDiscountType())) {
            discountAmount = orderValue.multiply(coupon.getDiscountValue()).divide(new BigDecimal("100"));
        }

        // Không cho phép giảm quá tổng giá trị đơn hàng
        if (discountAmount.compareTo(orderValue) > 0) {
            discountAmount = orderValue;
        }

        Map<String, Object> response = new HashMap<>();
        response.put("code", coupon.getCode());
        response.put("discountAmount", discountAmount);
        
        return ResponseEntity.ok(response);
    }
}