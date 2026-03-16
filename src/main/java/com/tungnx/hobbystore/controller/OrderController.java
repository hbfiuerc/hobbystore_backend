package com.tungnx.hobbystore.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.dto.OrderRequest;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.service.OrderService;
import com.tungnx.hobbystore.service.PdfExportService;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @Autowired
    private OrderService orderService;

    @Autowired
    private PdfExportService pdfExportService;

    @Autowired
    private OrderRepository orderRepository;

    @PostMapping
    public ResponseEntity<?> createOrder(@RequestBody OrderRequest request) {
        try {
            return ResponseEntity.ok(orderService.createOrder(request));
        } catch (RuntimeException e) {
            // Trả về lỗi 400 nếu không đủ hàng
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // API Xem lịch sử đơn hàng: GET /api/orders/my-orders?page=0&size=5
    @GetMapping("/my-orders")
    public ResponseEntity<?> getMyOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        
        return ResponseEntity.ok(orderService.getMyOrders(PageRequest.of(page, size)));
    }

    // API Xem chi tiết đơn hàng: GET /api/orders/{id}
    @GetMapping("/{id}")
    public ResponseEntity<?> getOrderDetail(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(orderService.getOrderDetail(id));
        } catch (RuntimeException e) {
            // Trả về lỗi 403 Forbidden nếu không có quyền
            if (e.getMessage().equals("Bạn không có quyền xem đơn hàng này!")) {
                return ResponseEntity.status(403).body(e.getMessage());
            }
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    @GetMapping("/{id}/export-invoice")
    public org.springframework.http.ResponseEntity<byte[]> exportInvoice(@PathVariable Long id) {
        try {
            // 1. Tìm đơn hàng theo ID 
            Order order = orderRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn hàng"));

            // 2. Sinh file PDF dạng byte
            byte[] pdfBytes = pdfExportService.generateOrderInvoicePdf(order);

            // 3. Đóng gói vào HTTP Header để trình duyệt tự hiểu đây là file tải về
            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "JP_Hobby_Invoice_" + id + ".pdf");

            return org.springframework.http.ResponseEntity.ok()
                    .headers(headers)
                    .body(pdfBytes);
                    
        } catch (Exception e) {
            System.err.println("Lỗi xuất PDF: " + e.getMessage());
            return org.springframework.http.ResponseEntity.internalServerError().build();
        }
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<?> cancelOrder(@PathVariable Long id) {
        try {
            orderService.cancelMyOrder(id);
            return ResponseEntity.ok("Hủy đơn hàng thành công!");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}