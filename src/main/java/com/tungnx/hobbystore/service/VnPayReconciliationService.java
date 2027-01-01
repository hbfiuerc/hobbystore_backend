package com.tungnx.hobbystore.service;

import java.util.EnumSet;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.config.VnPaySettings;
import com.tungnx.hobbystore.entity.PaymentAttempt;
import com.tungnx.hobbystore.enums.PaymentAttemptStatus;
import com.tungnx.hobbystore.exception.BusinessException;
import com.tungnx.hobbystore.repository.PaymentAttemptRepository;
import com.tungnx.hobbystore.service.OrderService.OrderPaymentStatus;

@Service
public class VnPayReconciliationService {
    private static final Set<PaymentAttemptStatus> UNRESOLVED =
            EnumSet.of(PaymentAttemptStatus.PENDING, PaymentAttemptStatus.EXPIRED, PaymentAttemptStatus.CANCELLED);

    private final VnPaySettings settings;
    private final PaymentAttemptRepository attempts;
    private final VnPayQueryClient queryClient;
    private final OrderService orders;

    public VnPayReconciliationService(
            VnPaySettings settings, PaymentAttemptRepository attempts, VnPayQueryClient queryClient,
            OrderService orders) {
        this.settings = settings;
        this.attempts = attempts;
        this.queryClient = queryClient;
        this.orders = orders;
    }

    public OrderPaymentStatus reconcileMyOrder(Long orderId) {
        OrderPaymentStatus current = orders.getMyOrderPaymentStatus(orderId);
        if (!settings.isConfigured() || "PAID".equals(current.paymentStatus())
                || "PARTIALLY_PAID".equals(current.paymentStatus()) || "REFUND_PENDING".equals(current.paymentStatus())) {
            return current;
        }
        reconcile(orderId);
        return orders.getMyOrderPaymentStatus(orderId);
    }

    public void checkBeforePayment(Long orderId) {
        settings.requireConfigured();
        OrderPaymentStatus current = orders.getMyOrderPaymentStatus(orderId);
        if (!current.canRetry()) return;
        if (!reconcile(orderId)) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Chưa xác minh được lần thanh toán trước. Vui lòng kiểm tra lại trạng thái trước khi thanh toán.");
        }
    }

    public boolean reconcile(Long orderId) {
        if (!settings.isConfigured()) return false;
        boolean definitive = true;
        for (PaymentAttempt attempt : attempts.findByOrderIdOrderByCreatedAtDesc(orderId)) {
            if (!"VNPAY".equals(attempt.getProvider()) || !UNRESOLVED.contains(attempt.getStatus())) continue;
            var result = queryClient.lookup(attempt);
            if (result.payment() != null) {
                orders.applyVnpayResult(result.payment());
                // The order lock in OrderService also protects against a simultaneous IPN.
                return true;
            }
            definitive &= result.definitive();
        }
        return definitive;
    }
}
