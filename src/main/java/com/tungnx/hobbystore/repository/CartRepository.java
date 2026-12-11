package com.tungnx.hobbystore.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.tungnx.hobbystore.entity.Cart;

@Repository
public interface CartRepository extends JpaRepository<Cart, Long> {
    
    
    Optional<Cart> findByUserId(Long userId);

    @Query("SELECT DISTINCT c FROM Cart c JOIN c.cartItems ci " +
           "WHERE c.updatedAt < :emailThreshold AND c.emailSent = false")
    List<Cart> findAbandonedCartsForEmail(@Param("emailThreshold") LocalDateTime emailThreshold);

    @Modifying
    @Query("DELETE FROM Cart c WHERE c.updatedAt < :threshold")
    int deleteOldCarts(@Param("threshold") LocalDateTime threshold);
}
