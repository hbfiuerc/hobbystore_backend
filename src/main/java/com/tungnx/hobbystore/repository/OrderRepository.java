package com.tungnx.hobbystore.repository;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tungnx.hobbystore.dto.stats.MonthlyRevenue;
import com.tungnx.hobbystore.dto.stats.OrderStatusStat;
import com.tungnx.hobbystore.entity.Order;

public interface OrderRepository extends JpaRepository<Order, Long>{
    
    // 1. Thống kê doanh thu theo tháng trong một năm cụ thể
    // Chỉ tính các đơn hàng đã hoàn tất (COMPLETED)
    @Query("SELECT MONTH(o.createdAt) as month, SUM(o.finalAmount) as totalAmount " +
           "FROM Order o " +
           "WHERE YEAR(o.createdAt) = :year AND o.status = 'COMPLETED' " +
           "GROUP BY MONTH(o.createdAt) " +
           "ORDER BY MONTH(o.createdAt) ASC")
    List<MonthlyRevenue> getMonthlyRevenue(@Param("year") int year);

    // 2. Đếm số lượng đơn hàng theo trạng thái
    @Query("SELECT o.status as status, COUNT(o) as count " +
           "FROM Order o " +
           "GROUP BY o.status")
    List<OrderStatusStat> getOrderStatusStats();
    
    // 3. Lấy doanh thu của ngày hôm nay (Dùng cho Card hiển thị nhanh)
    @Query("SELECT SUM(o.finalAmount) FROM Order o WHERE DATE(o.createdAt) = CURRENT_DATE AND o.status = 'COMPLETED'")
    Double getTodayRevenue();

    @Query("SELECT SUM(o.finalAmount) FROM Order o WHERE o.status = 'COMPLETED'")
    BigDecimal sumTotalRevenue();


    Page<Order> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
}
