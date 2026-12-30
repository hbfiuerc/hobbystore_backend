package com.tungnx.hobbystore.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.service.VnPayService;
import com.tungnx.hobbystore.service.VnPayService.IpnResponse;
import com.tungnx.hobbystore.service.VnPayService.PaymentReturnResult;
import com.tungnx.hobbystore.service.VnPayService.PaymentSession;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    private final VnPayService vnPayService;

    public PaymentController(VnPayService vnPayService) {
        this.vnPayService = vnPayService;
    }

    @GetMapping("/vnpay/availability")
    public Map<String, Boolean> getVnpayAvailability() {
        return Map.of("configured", vnPayService.isConfigured());
    }

    @PostMapping("/vnpay/create")
    public ResponseEntity<PaymentSession> createVnpaySession(
            @Valid @RequestBody CreatePaymentRequest body,
            HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        String clientIp = forwardedFor != null ? forwardedFor : request.getRemoteAddr();
        return ResponseEntity.ok(vnPayService.createPaymentSession(
                body.orderId(), body.orderInfo(), clientIp));
    }

    @GetMapping("/vnpay-return")
    public ResponseEntity<PaymentReturnResult> vnpayReturn(HttpServletRequest request) {
        return ResponseEntity.ok(vnPayService.verifyReturn(request));
    }

    @GetMapping("/vnpay-ipn")
    public ResponseEntity<IpnResponse> vnpayIpn(HttpServletRequest request) {
        return ResponseEntity.ok(vnPayService.processIpn(request));
    }

    @GetMapping("/orders/{orderId}/status")
    public ResponseEntity<?> getOrderPaymentStatus(@PathVariable Long orderId) {
        return ResponseEntity.ok(vnPayService.getOrderPaymentStatus(orderId));
    }

    public record CreatePaymentRequest(
            @NotNull Long orderId,
            @Size(max = 255) String orderInfo) {
    }
}
