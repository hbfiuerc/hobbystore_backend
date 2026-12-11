package com.tungnx.hobbystore.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.service.VnPayService;
import com.tungnx.hobbystore.service.VnPayService.PaymentResult;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    private final VnPayService vnPayService;

    public PaymentController(VnPayService vnPayService) {
        this.vnPayService = vnPayService;
    }

    @GetMapping("/create_url")
    public ResponseEntity<Map<String, String>> createPaymentUrl(
            @RequestParam("orderId") Long orderId,
            @RequestParam(value = "orderInfo", required = false) String orderInfo,
            @RequestParam(value = "amount", required = false) Long ignoredClientAmount,
            HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        String clientIp = forwardedFor != null ? forwardedFor : request.getRemoteAddr();
        String url = vnPayService.createPaymentUrl(orderId, orderInfo, clientIp);
        return ResponseEntity.ok(Map.of("url", url));
    }

    @GetMapping("/vnpay-return")
    public ResponseEntity<String> vnpayReturn(HttpServletRequest request) {
        PaymentResult result = vnPayService.processReturn(request);
        return result.successful()
                ? ResponseEntity.ok(result.message())
                : ResponseEntity.badRequest().body(result.message());
    }
}
