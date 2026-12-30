package com.tungnx.hobbystore.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.http.HttpStatus;

import com.tungnx.hobbystore.config.VnPaySettings;
import com.tungnx.hobbystore.dto.OrderRequest;
import com.tungnx.hobbystore.entity.Coupon;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.OrderItem;
import com.tungnx.hobbystore.entity.PaymentAttempt;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.ProductStatus;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.enums.PaymentAttemptStatus;
import com.tungnx.hobbystore.enums.PaymentStatus;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.BusinessException;
import com.tungnx.hobbystore.repository.CartRepository;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.PaymentAttemptRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.ProductTranslationRepository;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.service.OrderService.PaymentCallbackData;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private ProductRepository productRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private CouponService couponService;
    @Mock private EmailService emailService;
    @Mock private CurrentUserService currentUserService;
    @Mock private CartRepository cartRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private UserRepository userRepository;
    @Mock private PaymentAttemptRepository paymentAttemptRepository;
    @Mock private ProductTranslationRepository productTranslationRepository;

    private OrderService orderService;
    private User user;

    @BeforeEach
    void setUp() {
        orderService = createOrderService(new VnPaySettings("TEST", "test-secret"));
        user = new User();
        user.setId(1L);
        user.setUsername("buyer");
        user.setEmail(null);
        user.setRoles(new HashSet<>());
        lenient().when(currentUserService.requireCurrentUser()).thenReturn(user);
    }

    private OrderService createOrderService(VnPaySettings settings) {
        return new OrderService(
                productRepository, orderRepository, couponService, emailService,
                currentUserService, cartRepository, messagingTemplate, userRepository,
                paymentAttemptRepository, settings, productTranslationRepository);
    }

    @Test
    void createOrderIgnoresClientDiscountAndUsesDatabasePrice() {
        Product product = product(10L, "SKU-10", "125000", 5, false);
        when(productRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(99L);
            return order;
        });
        OrderRequest request = request(10L, 2, "VNPAY");
        request.setDiscountAmount(new BigDecimal("999999999"));

        Order order = orderService.createOrder(request);

        assertEquals(new BigDecimal("250000.00"), order.getTotalAmount());
        assertEquals(BigDecimal.ZERO, order.getDiscountAmount());
        assertEquals(new BigDecimal("250000.00"), order.getFinalAmount());
        assertEquals(3, product.getStockQuantity());
        assertEquals(PaymentStatus.PENDING, order.getPaymentStatus());
        org.junit.jupiter.api.Assertions.assertNotNull(order.getReservationExpiresAt());
    }

    @Test
    void createRegularCodOrderWithoutVnpayConfiguration() {
        orderService = createOrderService(new VnPaySettings("", ""));
        Product product = product(11L, "SKU-11", "150000", 4, false);
        when(productRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Order order = orderService.createOrder(request(11L, 2, "COD"));

        assertEquals("COD", order.getPaymentMethod());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(PaymentStatus.UNPAID, order.getPaymentStatus());
        assertEquals(new BigDecimal("300000.00"), order.getFinalAmount());
        assertEquals(2, product.getStockQuantity());
        org.junit.jupiter.api.Assertions.assertNull(order.getReservationExpiresAt());
        verifyNoInteractions(paymentAttemptRepository);
    }

    @Test
    void unavailableVnpayRejectsOrderBeforeChangingCartOrStock() {
        orderService = createOrderService(new VnPaySettings("TEST", ""));

        BusinessException failure = assertThrows(BusinessException.class,
                () -> orderService.createOrder(request(11L, 1, "VNPAY")));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, failure.getStatus());
        verifyNoInteractions(orderRepository, cartRepository, productRepository,
                couponService, paymentAttemptRepository);
    }

    @Test
    void amountBelowVnpayMinimumLeavesStockAndOrderUnchanged() {
        Product product = product(11L, "SKU-11", "4999", 4, false);
        when(productRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(product));

        assertThrows(BadRequestException.class,
                () -> orderService.createOrder(request(11L, 1, "VNPAY")));

        assertEquals(4, product.getStockQuantity());
        verifyNoInteractions(orderRepository, paymentAttemptRepository);
    }

    @Test
    void fullyDiscountedVnpayOrderIsConfirmedWithoutPaymentAttempt() {
        Product product = product(11L, "SKU-11", "150000", 4, false);
        when(productRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Coupon coupon = new Coupon();
        coupon.setCode("FULL");
        when(couponService.consume("FULL", new BigDecimal("150000")))
                .thenReturn(new CouponService.CouponApplication(coupon, new BigDecimal("150000")));
        OrderRequest request = request(11L, 1, "VNPAY");
        request.setCouponCode("FULL");

        Order order = orderService.createOrder(request);

        assertEquals(new BigDecimal("0.00"), order.getPaymentAmountDue());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        verifyNoInteractions(paymentAttemptRepository);
    }

    @Test
    void createOrderRejectsCodWhenDatabaseProductIsPreorder() {
        Product product = product(20L, "PRE-20", "500000", 2, true);
        when(productRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(product));
        OrderRequest request = request(20L, 1, "COD");
        request.setIsPreorder(false);

        assertThrows(BadRequestException.class, () -> orderService.createOrder(request));
        assertEquals(2, product.getStockQuantity());
        verifyNoInteractions(orderRepository);
    }

    @Test
    void thirdDeliveryRefusalCreatesWarningWithoutLockingUser() {
        Order order = shippingOrder(101L);
        when(orderRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(order));
        when(orderRepository.saveAndFlush(order)).thenReturn(order);
        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(orderRepository.countByUserIdAndStatus(user.getId(), OrderStatus.DELIVERY_REFUSED)).thenReturn(3L);

        orderService.updateOrderStatus(101L, "DELIVERY_REFUSED", "Khách từ chối nhận sau 3 lần liên hệ");

        assertEquals(OrderStatus.DELIVERY_REFUSED, order.getStatus());
        assertEquals(true, user.getEnabled());
        verify(userRepository, never()).save(any(User.class));
        verify(messagingTemplate).convertAndSend(
                org.mockito.ArgumentMatchers.eq("/topic/admin-notifications"),
                any(java.util.Map.class));
    }

    @Test
    void fourthDeliveryRefusalAutomaticallyLocksUser() {
        Order order = shippingOrder(102L);
        when(orderRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(order));
        when(orderRepository.saveAndFlush(order)).thenReturn(order);
        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(orderRepository.countByUserIdAndStatus(user.getId(), OrderStatus.DELIVERY_REFUSED)).thenReturn(4L);

        orderService.updateOrderStatus(102L, "DELIVERY_REFUSED", "Khách xác nhận không nhận hàng");

        assertEquals(false, user.getEnabled());
        assertEquals("Tự động khóa sau 4 lần không nhận hàng", user.getLockReason());
        verify(userRepository).save(user);
    }

    @Test
    void successfulPaymentCallbackIsAppliedOnlyOnce() {
        Order order = payableOrder(200L);
        PaymentAttempt attempt = paymentAttempt(order, "200_ref");
        when(paymentAttemptRepository.findByTransactionReference("200_ref"))
                .thenReturn(Optional.of(attempt));
        when(paymentAttemptRepository.findByTransactionReferenceForUpdate("200_ref"))
                .thenReturn(Optional.of(attempt));
        when(orderRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(order));

        PaymentCallbackData callback = callback("200_ref", true);
        var first = orderService.applyVnpayResult(callback);
        var duplicate = orderService.applyVnpayResult(callback);

        assertEquals(OrderService.PaymentCallbackOutcome.PROCESSED, first.outcome());
        assertEquals(OrderService.PaymentCallbackOutcome.ALREADY_PROCESSED, duplicate.outcome());
        assertEquals(PaymentAttemptStatus.SUCCEEDED, attempt.getStatus());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(new BigDecimal("100000"), order.getPaidAmount());
        assertEquals(0, order.getRemainingAmount().compareTo(BigDecimal.ZERO));
    }

    @Test
    void failedPaymentAttemptKeepsOrderAndStockReservedForRetry() {
        Order order = payableOrder(201L);
        PaymentAttempt attempt = paymentAttempt(order, "201_ref");
        when(paymentAttemptRepository.findByTransactionReference("201_ref"))
                .thenReturn(Optional.of(attempt));
        when(paymentAttemptRepository.findByTransactionReferenceForUpdate("201_ref"))
                .thenReturn(Optional.of(attempt));
        when(orderRepository.findByIdForUpdate(201L)).thenReturn(Optional.of(order));

        orderService.applyVnpayResult(callback("201_ref", false));

        assertEquals(PaymentAttemptStatus.FAILED, attempt.getStatus());
        assertEquals(PaymentStatus.FAILED, order.getPaymentStatus());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        verify(productRepository, never()).findByIdForUpdate(any());
        verify(couponService, never()).release(any());
    }

    @Test
    void expiredPaymentReleasesReservedStockAndCancelsOrder() {
        Order order = payableOrder(202L);
        order.setReservationExpiresAt(java.time.LocalDateTime.now().minusMinutes(1));
        Product product = product(30L, "SKU-30", "50000", 3, false);
        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setQuantity(2);
        order.getItems().add(item);
        PaymentAttempt attempt = paymentAttempt(order, "202_ref");
        when(orderRepository.findByIdForUpdate(202L)).thenReturn(Optional.of(order));
        when(productRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(product));
        when(paymentAttemptRepository.findByOrderIdAndStatus(202L, PaymentAttemptStatus.PENDING))
                .thenReturn(List.of(attempt), List.of());

        orderService.expirePendingPayment(202L, java.time.LocalDateTime.now());

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(PaymentStatus.EXPIRED, order.getPaymentStatus());
        assertEquals(PaymentAttemptStatus.EXPIRED, attempt.getStatus());
        assertEquals(5, product.getStockQuantity());
    }

    @Test
    void adminCannotConfirmUnpaidVnpayOrder() {
        Order order = payableOrder(203L);
        when(orderRepository.findByIdForUpdate(203L)).thenReturn(Optional.of(order));

        assertThrows(BadRequestException.class,
                () -> orderService.updateOrderStatus(203L, "CONFIRMED"));

        assertEquals(OrderStatus.PENDING, order.getStatus());
    }

    @Test
    void successfulCallbackAfterCancellationRequiresRefundReview() {
        Order order = payableOrder(204L);
        order.setStatus(OrderStatus.CANCELLED);
        order.setPaymentStatus(PaymentStatus.CANCELLED);
        PaymentAttempt attempt = paymentAttempt(order, "204_ref");
        attempt.setStatus(PaymentAttemptStatus.CANCELLED);
        when(paymentAttemptRepository.findByTransactionReference("204_ref"))
                .thenReturn(Optional.of(attempt));
        when(paymentAttemptRepository.findByTransactionReferenceForUpdate("204_ref"))
                .thenReturn(Optional.of(attempt));
        when(orderRepository.findByIdForUpdate(204L)).thenReturn(Optional.of(order));

        orderService.applyVnpayResult(callback("204_ref", true));

        assertEquals(PaymentAttemptStatus.REQUIRES_REVIEW, attempt.getStatus());
        assertEquals(PaymentStatus.REFUND_PENDING, order.getPaymentStatus());
        verify(messagingTemplate).convertAndSend(
                org.mockito.ArgumentMatchers.eq("/topic/admin-notifications"),
                any(java.util.Map.class));
    }

    private Order shippingOrder(Long id) {
        Order order = new Order();
        order.setId(id);
        order.setStatus(OrderStatus.SHIPPING_USER);
        order.setUser(user);
        return order;
    }

    private Order payableOrder(Long id) {
        Order order = new Order();
        order.setId(id);
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);
        order.setPaymentMethod("VNPAY");
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.setFinalAmount(new BigDecimal("100000"));
        order.setPaymentAmountDue(new BigDecimal("100000"));
        order.setPaidAmount(BigDecimal.ZERO);
        order.setRemainingAmount(new BigDecimal("100000"));
        order.setReservationExpiresAt(java.time.LocalDateTime.now().plusMinutes(20));
        return order;
    }

    private PaymentAttempt paymentAttempt(Order order, String reference) {
        PaymentAttempt attempt = new PaymentAttempt();
        attempt.setId(1L);
        attempt.setOrder(order);
        attempt.setProvider("VNPAY");
        attempt.setTransactionReference(reference);
        attempt.setAmount(new BigDecimal("100000"));
        attempt.setStatus(PaymentAttemptStatus.PENDING);
        attempt.setExpiresAt(java.time.LocalDateTime.now().plusMinutes(10));
        return attempt;
    }

    private PaymentCallbackData callback(String reference, boolean successful) {
        return new PaymentCallbackData(
                reference,
                new BigDecimal("100000"),
                successful,
                "gateway-123",
                successful ? "00" : "24",
                successful ? "00" : "02",
                "NCB",
                "ATM",
                java.time.LocalDateTime.now());
    }

    private OrderRequest request(Long productId, int quantity, String method) {
        OrderRequest.OrderItemRequest item = new OrderRequest.OrderItemRequest();
        item.setProductId(productId);
        item.setQuantity(quantity);
        OrderRequest request = new OrderRequest();
        request.setRecipientName("Nguyen Van A");
        request.setPhone("0900000000");
        request.setAddress("Da Nang");
        request.setPaymentMethod(method);
        request.setPaymentOption("FULL");
        request.setItems(List.of(item));
        return request;
    }

    private Product product(Long id, String sku, String price, int stock, boolean preorder) {
        Product product = new Product();
        product.setId(id);
        product.setSku(sku);
        product.setPriceVnd(new BigDecimal(price));
        product.setStockQuantity(stock);
        product.setIsPreorder(preorder);
        product.setStatus(preorder ? ProductStatus.PRE_ORDER : ProductStatus.IN_STOCK);
        product.setTranslations(new ArrayList<>());
        product.setImages(new ArrayList<>());
        return product;
    }
}
