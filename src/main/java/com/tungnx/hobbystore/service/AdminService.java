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

    // Lấy tất cả số liệu cho Dashboard
    public Map<String, Object> getDashboardStats(int year) {
        Map<String, Object> stats = new HashMap<>();

        // 1. Doanh thu theo tháng (Biểu đồ cột)
        List<MonthlyRevenue> revenueByMonth = orderRepository.getMonthlyRevenue(year);
        stats.put("revenueByMonth", revenueByMonth);

        // 2. Tỷ lệ trạng thái đơn hàng (Biểu đồ tròn)
        List<OrderStatusStat> orderStatusStats = orderRepository.getOrderStatusStats();
        stats.put("orderStatusStats", orderStatusStats);

        // 3. Các con số tổng quan (Cards)
        stats.put("totalUsers", userRepository.count());
        stats.put("totalProducts", productRepository.count());
        
        Double todayRevenue = orderRepository.getTodayRevenue();
        stats.put("todayRevenue", todayRevenue != null ? todayRevenue : 0.0);

        return stats;
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadImage(@RequestParam("file") MultipartFile file) {
        String imageUrl = cloudinaryService.uploadFile(file);
        // Trả về URL để Frontend hiển thị hoặc lưu vào list ảnh
        return ResponseEntity.ok(imageUrl);
    }
}
