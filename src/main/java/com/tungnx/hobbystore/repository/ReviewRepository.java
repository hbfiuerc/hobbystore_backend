package com.tungnx.hobbystore.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.entity.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    
    List<Review> findByProductIdOrderByCreatedAtDesc(Long productId);
    
    
    boolean existsByUserIdAndProductId(Long userId, Long productId);
}