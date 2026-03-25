package com.tungnx.hobbystore.controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.repository.OrderRepository;

@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {

    @Autowired
    private OrderRepository orderRepository;

    // 1. Lấy tất cả đơn hàng
    @GetMapping
    public ResponseEntity<?> getAllOrders() {
        // Lấy list giảm dần theo ID để đơn mới nhất hiện lên đầu
        List<Order> orders = orderRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        return ResponseEntity.ok(orders);
    }

    // 2. Cập nhật trạng thái
    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> updateOrderStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String newStatus = body.get("status");

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn hàng!"));

        order.setStatus(OrderStatus.valueOf(newStatus));
        orderRepository.save(order);

        return ResponseEntity.ok("Cập nhật trạng thái thành công!");
    }

    // 3. Xem chi tiết đơn hàng (GET /api/admin/orders/{id})
    @GetMapping("/{id}")
    public ResponseEntity<?> getOrderDetail(@PathVariable Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn hàng!"));
        return ResponseEntity.ok(order);
    }
}