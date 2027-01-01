package com.tungnx.hobbystore.controller;

import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.dto.AdminPaymentReviewDTO;
import com.tungnx.hobbystore.service.AdminPaymentReviewService;
import com.tungnx.hobbystore.service.AdminPaymentReviewService.ReviewNote;
import com.tungnx.hobbystore.service.OrderService;
import com.tungnx.hobbystore.service.PreorderBatchService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
public class AdminOrderController {

    private final OrderService orderService;
    private final AdminPaymentReviewService paymentReview;
    private final PreorderBatchService preorderBatches;

    public AdminOrderController(OrderService orderService, AdminPaymentReviewService paymentReview,
            PreorderBatchService preorderBatches) {
        this.orderService = orderService;
        this.paymentReview = paymentReview;
        this.preorderBatches = preorderBatches;
    }

    @GetMapping
    public ResponseEntity<?> getAllOrders(
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "id"));
        return ResponseEntity.ok(orderService.getAdminOrders(keyword, pageable));
    }

    @GetMapping("/pending")
    public ResponseEntity<?> getPendingOrders() {
        return ResponseEntity.ok(orderService.getPendingOrders());
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<String> updateOrderStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        String status = body.get("status");
        if (status == null) {
            throw new BadRequestException("Thiếu trạng thái đơn hàng");
        }
        orderService.updateOrderStatus(id, status, body.get("deliveryRefusalReason"));
        return ResponseEntity.ok("Cập nhật trạng thái thành công");
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getOrderDetail(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getAdminOrderDetail(id));
    }

    @GetMapping("/{id}/payments")
    public ResponseEntity<?> getPaymentAttempts(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getAdminPaymentAttempts(id));
    }

    @PutMapping("/{id}/items/{itemId}/preorder-batch")
    public ResponseEntity<Void> assignPreorderBatch(@PathVariable Long id, @PathVariable Long itemId,
            @RequestBody PreorderBatchAssignment request) {
        preorderBatches.assign(id, itemId, request.batchId());
        return ResponseEntity.noContent().build();
    }

    public record PreorderBatchAssignment(Long batchId) {
    }

    @GetMapping("/payment-review")
    public PagedModel<AdminPaymentReviewDTO> getPaymentReview(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        return new PagedModel<>(paymentReview.findOrders(keyword,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50))));
    }

    @GetMapping("/{id}/payment-review-notes")
    public PagedModel<ReviewNote> getPaymentReviewNotes(@PathVariable Long id,
            @RequestParam(defaultValue = "0") int page) {
        return new PagedModel<>(paymentReview.listNotes(id, PageRequest.of(Math.max(page, 0), 10)));
    }

    @PostMapping("/{id}/payment-review-notes")
    public ResponseEntity<ReviewNote> addPaymentReviewNote(@PathVariable Long id,
            @Valid @RequestBody PaymentNoteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentReview.addNote(id, request.message()));
    }

    public record PaymentNoteRequest(@NotBlank(message = "Vui lòng nhập ghi chú")
            @Size(max = 1000, message = "Ghi chú tối đa 1.000 ký tự") String message) {
    }
}
