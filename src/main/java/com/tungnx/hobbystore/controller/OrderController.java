package com.tungnx.hobbystore.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.dto.OrderCreatedResponse;
import com.tungnx.hobbystore.dto.OrderRequest;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.service.OrderService;
import com.tungnx.hobbystore.service.PdfExportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final PdfExportService pdfExportService;

    public OrderController(OrderService orderService, PdfExportService pdfExportService) {
        this.orderService = orderService;
        this.pdfExportService = pdfExportService;
    }

    @PostMapping
    public ResponseEntity<OrderCreatedResponse> createOrder(@Valid @RequestBody OrderRequest request) {
        Order order = orderService.createOrder(request);
        return ResponseEntity.ok(new OrderCreatedResponse(
                order.getId(),
                order.getStatus().name(),
                order.getTotalAmount(),
                order.getDiscountAmount(),
                order.getFinalAmount(),
                order.getPaymentAmountDue(),
                order.getPaymentStatus().name(),
                order.getReservationExpiresAt()));
    }

    @GetMapping("/my-orders")
    public ResponseEntity<?> getMyOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(required = false) String lang) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return ResponseEntity.ok(orderService.getMyOrders(PageRequest.of(safePage, safeSize), lang));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getOrderDetail(@PathVariable Long id, @RequestParam(required = false) String lang) {
        return ResponseEntity.ok(orderService.getOrderDetail(id, lang));
    }

    @GetMapping("/{id}/export-invoice")
    public ResponseEntity<byte[]> exportInvoice(@PathVariable Long id) throws Exception {
        Order order = orderService.getInvoiceOrder(id);
        byte[] pdfBytes = pdfExportService.generateOrderInvoicePdf(order);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=JP_Hobby_Invoice_" + id + ".pdf")
                .body(pdfBytes);
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<String> cancelOrder(@PathVariable Long id) {
        orderService.cancelMyOrder(id);
        return ResponseEntity.ok("Hủy đơn hàng thành công");
    }
}
