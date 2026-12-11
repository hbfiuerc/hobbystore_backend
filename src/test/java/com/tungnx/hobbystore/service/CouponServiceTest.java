package com.tungnx.hobbystore.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tungnx.hobbystore.entity.Coupon;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.repository.CouponRepository;

@ExtendWith(MockitoExtension.class)
class CouponServiceTest {

    @Mock
    private CouponRepository couponRepository;

    private CouponService couponService;

    @BeforeEach
    void setUp() {
        couponService = new CouponService(couponRepository);
    }

    @Test
    void consumeCalculatesPercentageAndIncrementsUsage() {
        Coupon coupon = coupon("SALE10", "PERCENTAGE", "10");
        coupon.setUsedCount(2);
        coupon.setUsageLimit(10);
        when(couponRepository.findByCodeForUpdate("SALE10")).thenReturn(Optional.of(coupon));

        var result = couponService.consume(" sale10 ", new BigDecimal("250000"));

        assertEquals(new BigDecimal("25000.00"), result.discountAmount());
        assertEquals(3, coupon.getUsedCount());
    }

    @Test
    void previewRejectsExpiredCoupon() {
        Coupon coupon = coupon("OLD", "FIXED", "50000");
        coupon.setEndDate(LocalDateTime.now().minusMinutes(1));
        when(couponRepository.findByCode("OLD")).thenReturn(Optional.of(coupon));

        assertThrows(BadRequestException.class,
                () -> couponService.preview("OLD", new BigDecimal("500000")));
    }

    private Coupon coupon(String code, String type, String value) {
        Coupon coupon = new Coupon();
        coupon.setCode(code);
        coupon.setDiscountType(type);
        coupon.setDiscountValue(new BigDecimal(value));
        coupon.setUsedCount(0);
        return coupon;
    }
}
