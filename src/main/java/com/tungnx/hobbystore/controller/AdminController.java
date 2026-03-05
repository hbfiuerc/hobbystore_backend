package com.tungnx.hobbystore.controller;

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
import com.tungnx.hobbystore.dto.ProductRequestDTO;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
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

    // API Upload ảnh: POST /api/admin/upload
    @PostMapping("/upload")
    public ResponseEntity<?> uploadImage(@RequestParam("file") MultipartFile file) {
        String imageUrl = cloudinaryService.uploadFile(file);
        return ResponseEntity.ok(imageUrl);
    }

    // API Thống kê: GET /api/admin/dashboard?year=2026
    @GetMapping("/dashboard")
    public ResponseEntity<?> getDashboardStats(@RequestParam(defaultValue = "2026") int year) {
        // Nếu user không truyền năm, mặc định lấy năm hiện tại
        if (year == 0) {
            year = Year.now().getValue();
        }
        return ResponseEntity.ok(adminService.getDashboardStats(year));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateOrderStatus(@PathVariable Long id, @RequestBody OrderStatusUpdateDTO request) {
        return ResponseEntity.ok(orderService.updateOrderStatus(id, request.getStatus()));
    }

    @GetMapping("/stats")
    public ResponseEntity<?> getDashboardStats() {
        Map<String, Object> response = new HashMap<>();

        // 1. Các con số tổng quan
        response.put("totalRevenue", orderRepository.sumTotalRevenue()); // Cần viết hàm này trong Repo
        response.put("totalOrders", orderRepository.count());
        response.put("totalProducts", productRepository.count());
        response.put("totalUsers", userRepository.count());

        // 2. Dữ liệu biểu đồ (Doanh thu 6 tháng gần nhất)
        // Đây là ví dụ trả về dữ liệu tĩnh để demo biểu đồ. 
        // Nếu muốn xịn, bạn phải viết Query GROUP BY MONTH trong SQL.
        List<Map<String, Object>> monthlyRevenue = List.of(
            Map.of("month", "T10", "revenue", 15000000),
            Map.of("month", "T11", "revenue", 22000000),
            Map.of("month", "T12", "revenue", 35000000),
            Map.of("month", "T01", "revenue", 12500000), // Tháng hiện tại
            Map.of("month", "T02", "revenue", 0)
        );
        response.put("chartData", monthlyRevenue);

        return ResponseEntity.ok(response);
    }
    // API Cập nhật (Sửa) sản phẩm
    @PutMapping("/products/{id}")
    public ResponseEntity<?> updateProduct(@PathVariable Long id, @RequestBody ProductRequestDTO request) {
        try {
            Product updatedProduct = adminProductService.updateProduct(id, request);
            return ResponseEntity.ok(updatedProduct); 
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Lỗi khi cập nhật: " + e.getMessage());
        }
    }

    
}