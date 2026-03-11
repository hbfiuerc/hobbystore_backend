package com.tungnx.hobbystore.controller;

import java.math.BigDecimal;
import java.time.Year;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.tungnx.hobbystore.dto.OrderStatusUpdateDTO;
import com.tungnx.hobbystore.dto.stats.MonthlyRevenue;
import com.tungnx.hobbystore.repository.CategoryRepository;
import com.tungnx.hobbystore.repository.ManufacturerRepository;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.SeriesRepository;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.service.AdminProductService;
import com.tungnx.hobbystore.service.AdminService;
import com.tungnx.hobbystore.service.CloudinaryService;
import com.tungnx.hobbystore.service.OrderService;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Autowired
    private CloudinaryService cloudinaryService;

    @Autowired
    private AdminService adminService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private AdminProductService adminProductService;

    @Autowired private OrderRepository orderRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;

    // 🌟 BỔ SUNG 3 REPOSITORY ĐỂ LẤY DỮ LIỆU DROPDOWN
    @Autowired private ManufacturerRepository manufacturerRepository;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private CategoryRepository categoryRepository;

    // API Upload ảnh: POST /api/admin/upload
    @PostMapping("/upload")
    public ResponseEntity<?> uploadImage(@RequestParam("file") MultipartFile file) {
        String imageUrl = cloudinaryService.uploadFile(file);
        return ResponseEntity.ok(imageUrl);
    }

    // API Thống kê: GET /api/admin/dashboard?year=2026
    @GetMapping("/dashboard")
    public ResponseEntity<?> getDashboardStats(@RequestParam(defaultValue = "2026") int year) {
        if (year == 0) {
            year = Year.now().getValue();
        }
        return ResponseEntity.ok(adminService.getDashboardStats(year));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateOrderStatus(@PathVariable Long id, @RequestBody OrderStatusUpdateDTO request) {
        return ResponseEntity.ok(orderService.updateOrderStatus(id, request.getStatus()));
    }

    // API Thống kê tổng quan: GET /api/admin/stats
    @GetMapping("/stats")
    public ResponseEntity<?> getDashboardStatsOverview() {
        Map<String, Object> response = new HashMap<>();

        // 1. Các con số tổng quan
        BigDecimal totalRevenue = orderRepository.sumTotalRevenue();
        response.put("totalRevenue", totalRevenue != null ? totalRevenue : BigDecimal.ZERO);
        response.put("totalOrders", orderRepository.count());
        response.put("totalProducts", productRepository.count());
        response.put("totalUsers", userRepository.count());

        // 2. Dữ liệu biểu đồ
        int currentYear = Year.now().getValue();
        List<MonthlyRevenue> revenueData = orderRepository.getMonthlyRevenue(currentYear);
        List<Map<String, Object>> chartData = new java.util.ArrayList<>();
        
        for (int i = 1; i <= 12; i++) {
            Map<String, Object> monthData = new HashMap<>();
            monthData.put("month", "T" + String.format("%02d", i));
            monthData.put("revenue", 0);
            chartData.add(monthData);
        }

        if (revenueData != null) {
            for (MonthlyRevenue data : revenueData) {
                int monthIndex = data.getMonth() - 1; 
                if (monthIndex >= 0 && monthIndex < 12) {
                    chartData.get(monthIndex).put("revenue", data.getTotalAmount());
                }
            }
        }

        response.put("chartData", chartData);
        return ResponseEntity.ok(response);
    }

    // 🌟 --- 3 API MỚI ĐỂ ĐỔ DỮ LIỆU VÀO DROPDOWN FRONTEND --- 🌟
    @GetMapping("/manufacturers")
    public ResponseEntity<?> getAllManufacturers() {
        return ResponseEntity.ok(manufacturerRepository.findAll());
    }

    @GetMapping("/series")
    public ResponseEntity<?> getAllSeries() {
        return ResponseEntity.ok(seriesRepository.findAll());
    }

    @GetMapping("/categories")
    public ResponseEntity<?> getAllCategories() {
        return ResponseEntity.ok(categoryRepository.findAll());
    }
}