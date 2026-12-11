package com.tungnx.hobbystore.controller;

import java.time.Year;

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
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.service.AdminService;
import com.tungnx.hobbystore.service.CloudinaryService;
import com.tungnx.hobbystore.service.OrderService;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final CloudinaryService cloudinaryService;
    private final AdminService adminService;
    private final OrderService orderService;

    public AdminController(
            CloudinaryService cloudinaryService,
            AdminService adminService,
            OrderService orderService) {
        this.cloudinaryService = cloudinaryService;
        this.adminService = adminService;
        this.orderService = orderService;
    }

    @PostMapping("/upload")
    public ResponseEntity<String> uploadImage(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new BadRequestException("Tệp tải lên không được để trống");
        }
        return ResponseEntity.ok(cloudinaryService.uploadFile(file));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<?> getDashboardStats(
            @RequestParam(defaultValue = "0") int year) {
        int selectedYear = year == 0 ? Year.now().getValue() : year;
        return ResponseEntity.ok(adminService.getDashboardStats(selectedYear));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<String> updateOrderStatus(
            @PathVariable Long id,
            @RequestBody OrderStatusUpdateDTO request) {
        if (request.getStatus() == null) {
            throw new BadRequestException("Thiếu trạng thái đơn hàng");
        }
        orderService.updateOrderStatus(id, request.getStatus());
        return ResponseEntity.ok("Cập nhật trạng thái thành công");
    }
}
