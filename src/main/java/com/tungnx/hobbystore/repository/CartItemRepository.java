package com.tungnx.hobbystore.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.tungnx.hobbystore.entity.CartItem;

@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    
    
    Optional<CartItem> findByCartIdAndProductId(Long cartId, Long productId);

    Optional<CartItem> findByIdAndCartUserId(Long id, Long userId);
    
    
    void deleteByCartId(Long cartId);
    @Modifying
    @Query("DELETE FROM CartItem ci WHERE ci.cart.updatedAt < :threshold")
    void deleteItemsByCartUpdatedAt(@Param("threshold") LocalDateTime threshold);
}
