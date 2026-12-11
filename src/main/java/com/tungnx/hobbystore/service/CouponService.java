package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.tungnx.hobbystore.entity.Coupon;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.repository.CouponRepository;

@Service
public class CouponService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final CouponRepository couponRepository;

    public CouponService(CouponRepository couponRepository) {
        this.couponRepository = couponRepository;
    }

    @Transactional(readOnly = true)
    public CouponApplication preview(String rawCode, BigDecimal orderValue) {
        String code = normalizeCode(rawCode);
        Coupon coupon = couponRepository.findByCode(code)
                .orElseThrow(() -> new BadRequestException("Mã giảm giá không tồn tại"));
        validate(coupon, orderValue);
        return new CouponApplication(coupon, calculateDiscount(coupon, orderValue));
    }

    @Transactional
    public CouponApplication consume(String rawCode, BigDecimal orderValue) {
        String code = normalizeCode(rawCode);
        Coupon coupon = couponRepository.findByCodeForUpdate(code)
                .orElseThrow(() -> new BadRequestException("Mã giảm giá không tồn tại"));
        validate(coupon, orderValue);
        coupon.setUsedCount(safeUsedCount(coupon) + 1);
        return new CouponApplication(coupon, calculateDiscount(coupon, orderValue));
    }

    @Transactional
    public void release(Coupon coupon) {
        if (coupon == null || coupon.getId() == null) {
            return;
        }
        Coupon lockedCoupon = couponRepository.findByCodeForUpdate(coupon.getCode()).orElse(null);
        if (lockedCoupon != null && safeUsedCount(lockedCoupon) > 0) {
            lockedCoupon.setUsedCount(safeUsedCount(lockedCoupon) - 1);
        }
    }

    public String normalizeCode(String rawCode) {
        if (!StringUtils.hasText(rawCode)) {
            throw new BadRequestException("Mã giảm giá không được để trống");
        }
        return rawCode.trim().toUpperCase(Locale.ROOT);
    }

    private void validate(Coupon coupon, BigDecimal orderValue) {
        if (orderValue == null || orderValue.signum() < 0) {
            throw new BadRequestException("Giá trị đơn hàng không hợp lệ");
        }

        LocalDateTime now = LocalDateTime.now();
        if (coupon.getStartDate() != null && now.isBefore(coupon.getStartDate())) {
            throw new BadRequestException("Mã giảm giá chưa đến thời gian sử dụng");
        }
        if (coupon.getEndDate() != null && now.isAfter(coupon.getEndDate())) {
            throw new BadRequestException("Mã giảm giá đã hết hạn");
        }
        if (coupon.getUsageLimit() != null && safeUsedCount(coupon) >= coupon.getUsageLimit()) {
            throw new BadRequestException("Mã giảm giá đã hết lượt sử dụng");
        }
        if (coupon.getMinOrderValue() != null && orderValue.compareTo(coupon.getMinOrderValue()) < 0) {
            throw new BadRequestException("Đơn hàng chưa đạt giá trị tối thiểu để dùng mã này");
        }
        if (coupon.getDiscountValue() == null || coupon.getDiscountValue().signum() <= 0) {
            throw new BadRequestException("Giá trị giảm giá không hợp lệ");
        }
    }

    private BigDecimal calculateDiscount(Coupon coupon, BigDecimal orderValue) {
        String type = coupon.getDiscountType() == null ? "" : coupon.getDiscountType().toUpperCase(Locale.ROOT);
        BigDecimal discount;
        if ("FIXED".equals(type) || "FIXED_AMOUNT".equals(type)) {
            discount = coupon.getDiscountValue();
        } else if ("PERCENTAGE".equals(type) || "PERCENT".equals(type)) {
            if (coupon.getDiscountValue().compareTo(ONE_HUNDRED) > 0) {
                throw new BadRequestException("Phần trăm giảm giá không được vượt quá 100%");
            }
            discount = orderValue.multiply(coupon.getDiscountValue())
                    .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        } else {
            throw new BadRequestException("Loại mã giảm giá không hợp lệ");
        }
        return discount.min(orderValue).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private int safeUsedCount(Coupon coupon) {
        return coupon.getUsedCount() == null ? 0 : coupon.getUsedCount();
    }

    public record CouponApplication(Coupon coupon, BigDecimal discountAmount) {
    }
}
