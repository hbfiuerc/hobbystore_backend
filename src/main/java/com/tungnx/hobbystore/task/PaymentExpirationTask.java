package com.tungnx.hobbystore.task;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.enums.PaymentStatus;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.service.OrderService;
import com.tungnx.hobbystore.service.VnPayReconciliationService;

@Component
public class PaymentExpirationTask {

    private static final Logger log = LoggerFactory.getLogger(PaymentExpirationTask.class);
    private static final java.util.Set<OrderStatus> AWAITING_PAYMENT =
            EnumSet.of(OrderStatus.PENDING, OrderStatus.PENDING_DEPOSIT);
    private static final java.util.Set<PaymentStatus> EXPIRABLE_PAYMENT_STATUSES =
            EnumSet.of(PaymentStatus.PENDING, PaymentStatus.FAILED);

    private final OrderRepository orderRepository;
    private final OrderService orderService;
    private final VnPayReconciliationService reconciliation;

    public PaymentExpirationTask(
            OrderRepository orderRepository, OrderService orderService, VnPayReconciliationService reconciliation) {
        this.orderRepository = orderRepository;
        this.orderService = orderService;
        this.reconciliation = reconciliation;
    }

    @Scheduled(cron = "${app.payment.expiration-cron:0 * * * * ?}")
    public void releaseExpiredReservations() {
        LocalDateTime now = LocalDateTime.now();
        List<Long> orderIds = orderRepository.findExpiredOnlinePaymentOrderIds(
                now, AWAITING_PAYMENT, EXPIRABLE_PAYMENT_STATUSES);
        for (Long orderId : orderIds) {
            try {
                reconciliation.reconcile(orderId);
                orderService.expirePendingPayment(orderId, now);
            } catch (RuntimeException ex) {
                log.error("Unable to expire payment reservation for order {}", orderId, ex);
            }
        }
    }
}
