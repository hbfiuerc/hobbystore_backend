package com.tungnx.hobbystore.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.dto.stats.MonthlyRevenue;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.UserRepository;

@RestController
@RequestMapping("/api/admin/stats")
public class AdminStatsController {

    @Autowired private OrderRepository orderRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;

    @GetMapping
    public ResponseEntity<?> getDashboardStats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        
        if (startDate == null) startDate = LocalDateTime.of(2026, 1, 1, 0, 0);
        if (endDate == null) endDate = LocalDateTime.now();

        Map<String, Object> stats = new HashMap<>();

        Double revenue = orderRepository.getRevenueInRange(startDate, endDate);
        Long orders = orderRepository.countOrdersInRange(startDate, endDate);
        
        stats.put("totalRevenue", revenue != null ? revenue : 0);
        stats.put("totalOrders", orders != null ? orders : 0);
        stats.put("totalProducts", productRepository.count());
        stats.put("totalUsers", userRepository.count());

        int year = startDate.getYear();
        
        Map<Integer, Double> monthlyMap = new TreeMap<>();
        for (int i = 1; i <= 12; i++) {
            monthlyMap.put(i, 0.0);
        }

        List<MonthlyRevenue> rawChartData = orderRepository.getMonthlyRevenue(year);
        
        if (rawChartData != null) {
            for (MonthlyRevenue r : rawChartData) {
                monthlyMap.put(r.getMonth(), r.getTotalAmount());
            }
        }

        List<Map<String, Object>> finalChartData = new ArrayList<>();
        monthlyMap.forEach((month, amount) -> {
            Map<String, Object> map = new HashMap<>();
            map.put("month", "T" + String.format("%02d", month)); 
            map.put("revenue", amount);
            finalChartData.add(map);
        });

        stats.put("chartData", finalChartData);

        return ResponseEntity.ok(stats);
    }
}