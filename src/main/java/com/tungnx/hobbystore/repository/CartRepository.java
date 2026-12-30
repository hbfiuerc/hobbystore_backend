package com.tungnx.hobbystore.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.entity.Cart;

@Repository
public interface CartRepository extends JpaRepository<Cart, Long> {
    
    
    Optional<Cart> findByUserId(Long userId);

    @Transactional(readOnly = true)
    @Query("""
            SELECT c FROM Cart c JOIN FETCH c.user
            WHERE c.updatedAt < :emailThreshold AND c.updatedAt >= :expirationThreshold
              AND c.emailSent = false AND c.cartItems IS NOT EMPTY
            """)
    List<Cart> findAbandonedCartsForEmail(@Param("emailThreshold") LocalDateTime emailThreshold,
                                          @Param("expirationThreshold") LocalDateTime expirationThreshold);

    // Skip Cart's @PreUpdate callback so a reminder does not count as customer activity.
    @Transactional
    @Modifying
    @Query("""
            UPDATE Cart c SET c.emailSent = true
            WHERE c.id = :cartId AND c.updatedAt = :lastActivity AND c.emailSent = false
            """)
    int markReminderSent(@Param("cartId") Long cartId, @Param("lastActivity") LocalDateTime lastActivity);

    @Modifying
    @Query("DELETE FROM Cart c WHERE c.updatedAt < :threshold")
    int deleteOldCarts(@Param("threshold") LocalDateTime threshold);
}
