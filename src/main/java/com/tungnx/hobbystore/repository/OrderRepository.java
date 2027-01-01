package com.tungnx.hobbystore.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import com.tungnx.hobbystore.dto.stats.MonthlyRevenue;
import com.tungnx.hobbystore.dto.stats.OrderStatusStat;
import com.tungnx.hobbystore.dto.AdminPaymentReviewDTO;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long>{
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);
    
    // Thống kê
    // Chỉ tính các đơn hàng đã hoàn tất 
    @Query("SELECT MONTH(o.createdAt) as month, SUM(o.finalAmount) as totalAmount " +
           "FROM Order o " +
           "WHERE YEAR(o.createdAt) = :year AND o.status = 'COMPLETED' " +
           "GROUP BY MONTH(o.createdAt) " +
           "ORDER BY MONTH(o.createdAt) ASC")
    List<MonthlyRevenue> getMonthlyRevenue(@Param("year") int year);

    // Đếm số lượng đơn hàng theo trạng thái
    @Query("SELECT o.status as status, COUNT(o) as count " +
           "FROM Order o " +
           "GROUP BY o.status")
    List<OrderStatusStat> getOrderStatusStats();
    
    // Lấy doanh thu của ngày hôm nay 
    @Query("SELECT SUM(o.finalAmount) FROM Order o WHERE o.status = 'COMPLETED'")
    BigDecimal sumTotalRevenue();

    
    @Query("SELECT CASE WHEN COUNT(o) > 0 THEN true ELSE false END FROM Order o JOIN o.items i WHERE o.user.id = :userId AND i.product.id = :productId AND o.status = 'COMPLETED'")
    boolean hasUserPurchasedProduct(@Param("userId") Long userId, @Param("productId") Long productId);

    @Query("SELECT o FROM Order o WHERE o.status NOT IN ('COMPLETED', 'CANCELLED', 'DELIVERY_REFUSED') ORDER BY o.createdAt DESC")
    List<Order> findPendingOrders();


    @Query("SELECT SUM(o.finalAmount) FROM Order o WHERE o.createdAt >= :startDate AND o.createdAt <= :endDate AND o.status = 'COMPLETED'")
    Double getRevenueInRange(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.createdAt >= :startDate AND o.createdAt <= :endDate AND o.status = 'COMPLETED'")
    Long countOrdersInRange(@Param("startDate") java.time.LocalDateTime startDate, @Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT o FROM Order o WHERE " +
       "CAST(o.id AS string) LIKE %:keyword% OR " +
       "LOWER(o.recipientName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
       "o.recipientPhone LIKE %:keyword%")
       Page<Order> searchOrders(@Param("keyword") String keyword, Pageable pageable);

    Page<Order> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    long countByUserIdAndStatus(Long userId, OrderStatus status);

    @Query("""
            SELECT new com.tungnx.hobbystore.dto.AdminPaymentReviewDTO(
                o.id, u.username, o.createdAt, o.status, o.paymentStatus, o.paymentAmountDue, o.paidAmount)
            FROM Order o LEFT JOIN o.user u
            WHERE o.paymentMethod = 'VNPAY'
              AND (o.paymentStatus = 'REFUND_PENDING'
                   OR (o.status IN ('PENDING', 'PENDING_DEPOSIT') AND o.paymentStatus = 'PENDING'
                       AND EXISTS (SELECT 1 FROM PaymentAttempt p WHERE p.order = o
                                   AND p.provider = 'VNPAY' AND p.status = 'PENDING'
                                   AND p.createdAt <= :cutoff)))
              AND (o.id = :orderId OR (:orderOnly = false AND
                   (:keyword = '' OR LOWER(u.username) LIKE CONCAT('%', :keyword, '%') ESCAPE '!'
                    OR EXISTS (SELECT 1 FROM PaymentAttempt p WHERE p.order = o
                               AND LOWER(p.transactionReference) LIKE CONCAT('%', :keyword, '%') ESCAPE '!'))))
            ORDER BY CASE WHEN o.paymentStatus = 'REFUND_PENDING' THEN 0 ELSE 1 END, o.createdAt, o.id
            """)
    Page<AdminPaymentReviewDTO> findPaymentsForReview(
            @Param("cutoff") LocalDateTime cutoff,
            @Param("keyword") String keyword,
            @Param("orderId") long orderId,
            @Param("orderOnly") boolean orderOnly,
            Pageable pageable);

    @Query("SELECT o.id FROM Order o WHERE o.paymentMethod = 'VNPAY' " +
           "AND o.status IN :orderStatuses " +
           "AND o.paymentStatus IN :paymentStatuses " +
           "AND o.reservationExpiresAt IS NOT NULL AND o.reservationExpiresAt <= :now")
    List<Long> findExpiredOnlinePaymentOrderIds(
            @Param("now") java.time.LocalDateTime now,
            @Param("orderStatuses") java.util.Set<OrderStatus> orderStatuses,
            @Param("paymentStatuses") java.util.Set<PaymentStatus> paymentStatuses);
}
