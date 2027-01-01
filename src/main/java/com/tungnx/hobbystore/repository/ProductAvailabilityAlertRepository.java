package com.tungnx.hobbystore.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tungnx.hobbystore.entity.ProductAvailabilityAlert;
import jakarta.persistence.LockModeType;

public interface ProductAvailabilityAlertRepository extends JpaRepository<ProductAvailabilityAlert, Long> {
    boolean existsByUserIdAndProductIdAndSentAtIsNull(Long userId, Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ProductAvailabilityAlert> findByUserIdAndProductId(Long userId, Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM ProductAvailabilityAlert a WHERE a.id = :id")
    Optional<ProductAvailabilityAlert> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT a.id FROM ProductAvailabilityAlert a JOIN a.product p JOIN a.user u
            WHERE a.sentAt IS NULL AND a.nextAttemptAt <= :now AND u.enabled = true AND u.email <> ''
              AND (p.isDeleted IS NULL OR p.isDeleted = false)
              AND p.stockQuantity > 0 AND p.priceVnd >= 0
              AND (p.status IS NULL OR p.status NOT IN ('OUT_OF_STOCK', 'COMING_SOON'))
            ORDER BY a.nextAttemptAt, a.id
            """)
    List<Long> findReadyForDelivery(@Param("now") LocalDateTime now, Pageable pageable);
}
