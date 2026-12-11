package com.tungnx.hobbystore.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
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

import com.tungnx.hobbystore.dto.OrderRequest;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.ProductStatus;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.repository.CartRepository;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private ProductRepository productRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private CouponService couponService;
    @Mock private EmailService emailService;
    @Mock private CurrentUserService currentUserService;
    @Mock private CartRepository cartRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;

    private OrderService orderService;
    private User user;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(
                productRepository, orderRepository, couponService, emailService,
                currentUserService, cartRepository, messagingTemplate);
        user = new User();
        user.setId(1L);
        user.setUsername("buyer");
        user.setEmail(null);
        user.setRoles(new HashSet<>());
        when(currentUserService.requireCurrentUser()).thenReturn(user);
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
