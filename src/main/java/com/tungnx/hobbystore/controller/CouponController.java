package com.tungnx.hobbystore.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.entity.Coupon;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.CouponRepository;
import com.tungnx.hobbystore.service.CouponService;
import com.tungnx.hobbystore.service.CouponService.CouponApplication;

@RestController
@RequestMapping("/api/coupons")
public class CouponController {

    private static final Set<String> SUPPORTED_TYPES =
            Set.of("FIXED", "FIXED_AMOUNT", "PERCENTAGE", "PERCENT");

    private final CouponRepository couponRepository;
    private final CouponService couponService;

    public CouponController(CouponRepository couponRepository, CouponService couponService) {
        this.couponRepository = couponRepository;
        this.couponService = couponService;
    }

    @PostMapping("/validate")
    public ResponseEntity<Map<String, Object>> validateCoupon(@RequestBody Map<String, Object> payload) {
        Object rawCode = payload.get("code");
        Object rawOrderValue = payload.get("orderValue");
        if (rawCode == null || rawOrderValue == null) {
            throw new BadRequestException("Thiếu mã giảm giá hoặc giá trị đơn hàng");
        }
        BigDecimal orderValue;
        try {
            orderValue = new BigDecimal(rawOrderValue.toString());
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Giá trị đơn hàng không hợp lệ");
        }
        CouponApplication result = couponService.preview(rawCode.toString(), orderValue);
        return ResponseEntity.ok(Map.of(
                "code", result.coupon().getCode(),
                "discountAmount", result.discountAmount()));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<List<Coupon>> getAllCoupons() {
        return ResponseEntity.ok(couponRepository.findAll());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<Coupon> createCoupon(@RequestBody Coupon coupon) {
        coupon.setCode(couponService.normalizeCode(coupon.getCode()));
        validateDefinition(coupon);
        if (couponRepository.findByCode(coupon.getCode()).isPresent()) {
            throw new BadRequestException("Mã giảm giá đã tồn tại");
        }
        coupon.setUsedCount(0);
        return ResponseEntity.ok(couponRepository.save(coupon));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<Coupon> updateCoupon(@PathVariable Long id, @RequestBody Coupon details) {
        Coupon coupon = couponRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy mã giảm giá"));
        validateDefinition(details);
        coupon.setDiscountType(details.getDiscountType().toUpperCase(Locale.ROOT));
        coupon.setDiscountValue(details.getDiscountValue());
        coupon.setMinOrderValue(details.getMinOrderValue());
        coupon.setStartDate(details.getStartDate());
        coupon.setEndDate(details.getEndDate());
        coupon.setUsageLimit(details.getUsageLimit());
        return ResponseEntity.ok(couponRepository.save(coupon));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<String> deleteCoupon(@PathVariable Long id) {
        Coupon coupon = couponRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy mã giảm giá"));
        couponRepository.delete(coupon);
        return ResponseEntity.ok("Đã xóa mã giảm giá");
    }

    private void validateDefinition(Coupon coupon) {
        String type = coupon.getDiscountType() == null
                ? ""
                : coupon.getDiscountType().trim().toUpperCase(Locale.ROOT);
        if (!SUPPORTED_TYPES.contains(type)) {
            throw new BadRequestException("Loại mã giảm giá không hợp lệ");
        }
        coupon.setDiscountType(type);
        if (coupon.getDiscountValue() == null || coupon.getDiscountValue().signum() <= 0) {
            throw new BadRequestException("Giá trị giảm phải lớn hơn 0");
        }
        if (("PERCENTAGE".equals(type) || "PERCENT".equals(type))
                && coupon.getDiscountValue().compareTo(new BigDecimal("100")) > 0) {
            throw new BadRequestException("Phần trăm giảm không được vượt quá 100");
        }
        if (coupon.getMinOrderValue() != null && coupon.getMinOrderValue().signum() < 0) {
            throw new BadRequestException("Giá trị đơn tối thiểu không hợp lệ");
        }
        if (coupon.getUsageLimit() != null && coupon.getUsageLimit() <= 0) {
            throw new BadRequestException("Giới hạn lượt dùng phải lớn hơn 0");
        }
        if (coupon.getStartDate() != null && coupon.getEndDate() != null
                && !coupon.getEndDate().isAfter(coupon.getStartDate())) {
            throw new BadRequestException("Thời gian kết thúc phải sau thời gian bắt đầu");
        }
    }
}
