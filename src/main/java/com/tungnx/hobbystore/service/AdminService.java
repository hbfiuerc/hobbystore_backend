package com.tungnx.hobbystore.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.UserRepository;

@Service
public class AdminService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public AdminService(
            OrderRepository orderRepository,
            UserRepository userRepository,
            ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardStats(int year) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("revenueByMonth", orderRepository.getMonthlyRevenue(year));
        stats.put("orderStatusStats", orderRepository.getOrderStatusStats());
        stats.put("totalUsers", userRepository.count());
        stats.put("totalProducts", productRepository.count());

        LocalDate today = LocalDate.now();
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay().minusNanos(1);
        Double todayRevenue = orderRepository.getRevenueInRange(start, end);
        stats.put("todayRevenue", todayRevenue == null ? 0.0 : todayRevenue);
        return stats;
    }
}
