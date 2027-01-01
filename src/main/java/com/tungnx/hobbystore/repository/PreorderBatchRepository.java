package com.tungnx.hobbystore.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tungnx.hobbystore.entity.PreorderBatch;
import jakarta.persistence.LockModeType;

public interface PreorderBatchRepository extends JpaRepository<PreorderBatch, Long> {
    @EntityGraph(attributePaths = "product")
    Page<PreorderBatch> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "product")
    Page<PreorderBatch> findByProductSkuIgnoreCase(String sku, Pageable pageable);

    List<PreorderBatch> findByProductIdOrderByExpectedOnAscIdAsc(Long productId);

    boolean existsByProductIdAndCode(Long productId, String code);

    boolean existsByProductIdAndCodeAndIdNot(Long productId, String code, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM PreorderBatch b WHERE b.id = :id")
    Optional<PreorderBatch> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT i.preorderBatch.id AS batchId, SUM(i.quantity) AS assigned
            FROM OrderItem i
            WHERE i.preorderBatch.id IN :ids AND i.order.status <> 'CANCELLED'
            GROUP BY i.preorderBatch.id
            """)
    List<BatchAllocation> findAllocations(@Param("ids") Collection<Long> ids);

    interface BatchAllocation {
        Long getBatchId();
        long getAssigned();
    }
}
