package com.tungnx.hobbystore.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import com.tungnx.hobbystore.dto.stats.MonthlyRevenue;
import com.tungnx.hobbystore.dto.stats.OrderStatusStat;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.UserRepository;

@Service
public class AdminService {

    @Autowired
    private OrderRepository orderRepository;
    
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CloudinaryService cloudinaryService;

    public Map<String, Object> getDashboardStats(int year) {
        Map<String, Object> stats = new HashMap<>();

        List<MonthlyRevenue> revenueByMonth = orderRepository.getMonthlyRevenue(year);
        stats.put("revenueByMonth", revenueByMonth);

        List<OrderStatusStat> orderStatusStats = orderRepository.getOrderStatusStats();
        stats.put("orderStatusStats", orderStatusStats);

        stats.put("totalUsers", userRepository.count());
        stats.put("totalProducts", productRepository.count());
        
        Double todayRevenue = orderRepository.getTodayRevenue();
        stats.put("todayRevenue", todayRevenue != null ? todayRevenue : 0.0);

        return stats;
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadImage(@RequestParam("file") MultipartFile file) {
        String imageUrl = cloudinaryService.uploadFile(file);
        
        return ResponseEntity.ok(imageUrl);
    }
}
