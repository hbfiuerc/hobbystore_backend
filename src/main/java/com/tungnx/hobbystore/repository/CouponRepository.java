package com.tungnx.hobbystore.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.entity.Coupon;

public interface CouponRepository extends JpaRepository<Coupon, Long> {
    Optional<Coupon> findByCode(String code);
}