package com.tungnx.hobbystore.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {
    
    // Tìm user bằng username để đăng nhập 
    Optional<User> findByUsername(String username);
    
    
    Optional<User> findByEmail(String email);
    
    // Kiểm tra tồn tại để validate khi đăng ký
    Boolean existsByUsername(String username);
    Boolean existsByEmail(String email);
}