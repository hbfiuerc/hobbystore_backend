package com.tungnx.hobbystore.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.entity.Address;

public interface AddressRepository extends JpaRepository<Address, Long> {
    // Tìm tất cả địa chỉ của 1 user
    List<Address> findByUserId(Long userId);
}