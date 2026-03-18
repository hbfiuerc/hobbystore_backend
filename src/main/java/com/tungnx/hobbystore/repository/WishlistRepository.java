package com.tungnx.hobbystore.repository;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.entity.Wishlist;
import com.tungnx.hobbystore.entity.WishlistId;

public interface WishlistRepository extends JpaRepository<Wishlist, WishlistId> {
    boolean existsByUserIdAndProductId(Long userId, Long productId);
    void deleteByUserIdAndProductId(Long userId, Long productId);
    List<Wishlist> findByUserId(Long userId);
}