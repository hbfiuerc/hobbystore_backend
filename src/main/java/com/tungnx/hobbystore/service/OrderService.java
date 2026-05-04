package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.dto.OrderDetailDTO;
import com.tungnx.hobbystore.dto.OrderHistoryDTO;
import com.tungnx.hobbystore.dto.OrderRequest;
import com.tungnx.hobbystore.entity.Cart;
import com.tungnx.hobbystore.entity.CartItem;
import com.tungnx.hobbystore.entity.Coupon;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.OrderItem;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.repository.CartRepository;
import com.tungnx.hobbystore.repository.CouponRepository;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.UserRepository;

@Service
public class OrderService {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired 
    private CouponRepository couponRepository;

    @Autowired
    private EmailService emailService; 
    
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    @Transactional
    public Order createOrder(OrderRequest request) {
        Order order = new Order();

        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng!"));

        List<CartItem> itemsToProcess = new ArrayList<>();
        Cart dbCart = null; 

        if (request.getItems() != null && !request.getItems().isEmpty()) {
            for (OrderRequest.OrderItemRequest itemReq : request.getItems()) {
                Product p = productRepository.findById(itemReq.getProductId())
                        .orElseThrow(() -> new RuntimeException("Sản phẩm không tồn tại"));
                CartItem tempItem = new CartItem();
                tempItem.setProduct(p);
                tempItem.setQuantity(itemReq.getQuantity());
                itemsToProcess.add(tempItem);
            }
        } else {
            dbCart = cartRepository.findByUserId(currentUser.getId()) 
                    .orElseThrow(() -> new RuntimeException("Giỏ hàng của bạn đang trống!"));
            
            itemsToProcess.addAll(dbCart.getCartItems());
            if (itemsToProcess.isEmpty()) throw new RuntimeException("Giỏ hàng trống!");
            
            order.setCart(dbCart); 
        }

        if (request.getCouponCode() != null && !request.getCouponCode().isEmpty()) {
            Coupon coupon = couponRepository.findByCode(request.getCouponCode())
                    .orElseThrow(() -> new RuntimeException("Mã giảm giá không tồn tại hoặc hết hạn"));
                    coupon.setUsedCount(coupon.getUsedCount() + 1); 
                    couponRepository.save(coupon);
            order.setCoupon(coupon); 
        }

        order.setUser(currentUser);
        order.setRecipientName(request.getRecipientName());
        order.setRecipientPhone(request.getPhone());
        order.setShippingAddress(request.getAddress());
        order.setPaymentMethod(request.getPaymentMethod());

        if (Boolean.TRUE.equals(request.getIsPreorder()) && "COD".equalsIgnoreCase(request.getPaymentMethod())) {
            throw new RuntimeException("Đơn hàng Pre-order bắt buộc phải thanh toán cọc qua VNPay.");
        }

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem cartItem : itemsToProcess) {
            Product product = cartItem.getProduct();
            int quantity = cartItem.getQuantity();

            if (product.getStockQuantity() < quantity) {
                throw new RuntimeException("Sản phẩm " + product.getSku() + " không đủ hàng!");
            }

            product.setStockQuantity(product.getStockQuantity() - quantity);
            productRepository.save(product);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setQuantity(quantity);
            orderItem.setPriceAtPurchase(product.getPriceVnd());
            String snapshotName = "Mô hình Hobby";
            if (product.getTranslations() != null && !product.getTranslations().isEmpty()) {
                snapshotName = product.getTranslations().stream()
                        .filter(t -> "vi".equalsIgnoreCase(t.getId().getLanguageCode()))
                        .map(t -> t.getName())
                        .findFirst()
                        .orElse(product.getTranslations().get(0).getName()); 
            }
            orderItem.setProductNameSnapshot(snapshotName);

            order.getItems().add(orderItem);

            BigDecimal lineTotal = product.getPriceVnd().multiply(BigDecimal.valueOf(quantity));
            totalAmount = totalAmount.add(lineTotal);
        }

        order.setTotalAmount(totalAmount);
        BigDecimal discount = request.getDiscountAmount() != null ? request.getDiscountAmount() : BigDecimal.ZERO;
        order.setDiscountAmount(discount);
        
        BigDecimal finalAmt = totalAmount.subtract(discount);
        order.setFinalAmount(finalAmt.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : finalAmt);

        if (Boolean.TRUE.equals(request.getIsPreorder())) {
            order.setStatus("DEPOSIT".equals(request.getPaymentOption()) ? OrderStatus.PENDING_DEPOSIT : OrderStatus.PENDING);
        } else {
            order.setStatus(OrderStatus.PENDING);
        }
        
        order.setPaidAmount(BigDecimal.ZERO);
        order.setRemainingAmount(order.getFinalAmount());

        Order savedOrder = orderRepository.save(order);

        if (dbCart != null) {
            dbCart.getCartItems().clear();
            cartRepository.save(dbCart);
        }

        boolean isOnlinePayment = !"COD".equalsIgnoreCase(savedOrder.getPaymentMethod());
        if (!isOnlinePayment) {
            if (currentUser.getEmail() != null) {
                emailService.sendOrderConfirmation(currentUser.getEmail(), savedOrder);
            }
            sendOrderNotificationToAdmin(savedOrder, false);
        }

        return savedOrder;
    }

    public void sendOrderNotificationToAdmin(Order order, boolean isPaid) {
        java.util.Map<String, Object> notifPayload = new java.util.HashMap<>();
        notifPayload.put("orderId", order.getId());
        notifPayload.put("total", order.getTotalAmount());
        notifPayload.put("method", order.getPaymentMethod());
        notifPayload.put("isPaid", isPaid);
        notifPayload.put("time", java.time.LocalTime.now().toString());

        
        messagingTemplate.convertAndSend("/topic/admin-notifications", notifPayload);
    }

    public Page<OrderHistoryDTO> getMyOrders(Pageable pageable) {
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng!"));

        Page<Order> orders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId(), pageable);

        return orders.map(order -> {
            OrderHistoryDTO dto = new OrderHistoryDTO();
            dto.setId(order.getId());
            dto.setCreatedAt(order.getCreatedAt());
            dto.setFinalAmount(order.getFinalAmount());
            dto.setStatus(order.getStatus().toString());
            dto.setRecipientName(order.getRecipientName());

            if (!order.getItems().isEmpty()) {
                OrderItem firstItem = order.getItems().get(0);
                dto.setFirstProductName(firstItem.getProductNameSnapshot());
                dto.setTotalItems(order.getItems().size());
                dto.setFirstProductImage(null); 
            }
            return dto;
        });
    }

    public OrderDetailDTO getOrderDetail(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn hàng!"));

        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new RuntimeException("Lỗi xác thực user"));

        boolean isAdmin = currentUser.getRoles().stream()
                .anyMatch(r -> r.getName().equals("ROLE_ADMIN"));
        
        if (!order.getUser().getId().equals(currentUser.getId()) && !isAdmin) {
            throw new RuntimeException("Bạn không có quyền xem đơn hàng này!");
        }

        OrderDetailDTO dto = new OrderDetailDTO();
        dto.setId(order.getId());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setStatus(order.getStatus().toString());
        dto.setRecipientName(order.getRecipientName());
        dto.setRecipientPhone(order.getRecipientPhone());
        dto.setShippingAddress(order.getShippingAddress());
        dto.setPaymentMethod(order.getPaymentMethod()); 
        dto.setFinalAmount(order.getFinalAmount());
        dto.setPaidAmount(order.getPaidAmount());
        dto.setRemainingAmount(order.getRemainingAmount());
        dto.setCouponCode(order.getCouponCode());
        dto.setDiscountAmount(order.getDiscountAmount());
        
        List<OrderDetailDTO.OrderItemDetailDTO> itemDTOs = order.getItems().stream().map(item -> {
            OrderDetailDTO.OrderItemDetailDTO itemDto = new OrderDetailDTO.OrderItemDetailDTO();
            itemDto.setProductId(item.getProduct() != null ? item.getProduct().getId() : null);
            itemDto.setProductName(item.getProductNameSnapshot()); 
            itemDto.setQuantity(item.getQuantity());
            itemDto.setPrice(item.getPriceAtPurchase());
            itemDto.setSubTotal(item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity())));
            
            
            if (item.getProduct() != null && item.getProduct().getImages() != null && !item.getProduct().getImages().isEmpty()) {
                
                String imageUrl = item.getProduct().getImages().stream()
                    .filter(img -> img.getIsThumbnail() != null && img.getIsThumbnail())
                    .map(img -> img.getImageUrl())
                    .findFirst()
                    .orElse(item.getProduct().getImages().get(0).getImageUrl());
                
                itemDto.setProductImage(imageUrl);
            }

            return itemDto;
        }).toList(); 

        dto.setItems(itemDTOs);
        return dto;
    }

    public Order updateOrderStatus(Long orderId, String newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if ("CANCELLED".equals(order.getStatus().name())) {
            throw new RuntimeException("Không thể cập nhật đơn hàng đã hủy");
        }

        order.setStatus(OrderStatus.valueOf(newStatus));
        return orderRepository.save(order);
    }

    @Transactional
    public void confirmOrderPayment(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn hàng ID: " + orderId));

        BigDecimal discountAmount = order.getDiscountAmount() != null ? order.getDiscountAmount() : BigDecimal.ZERO;

        
        if (order.getStatus() == OrderStatus.PENDING_DEPOSIT) {
            order.setStatus(OrderStatus.DEPOSITED); 
            
            
            BigDecimal exactDepositAmount = BigDecimal.ZERO;
            
            for (OrderItem item : order.getItems()) {
                Product product = item.getProduct();
                BigDecimal itemTotalPrice = item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity()));
                
                boolean isProductPreorder = Boolean.TRUE.equals(product.getIsPreorder()) || 
                                            (product.getStatus() != null && "PRE_ORDER".equals(product.getStatus().name()));
                
                if (isProductPreorder) {
                    BigDecimal depositPerItem = product.getDepositAmount() != null 
                            ? product.getDepositAmount() 
                            : item.getPriceAtPurchase().multiply(new BigDecimal("0.5"));
                            
                    exactDepositAmount = exactDepositAmount.add(depositPerItem.multiply(BigDecimal.valueOf(item.getQuantity())));
                } else {
                    exactDepositAmount = exactDepositAmount.add(itemTotalPrice);
                }
            }
            
            
            BigDecimal actualPaid = exactDepositAmount.subtract(discountAmount);
            if (actualPaid.compareTo(BigDecimal.ZERO) < 0) {
                actualPaid = BigDecimal.ZERO;
            }

            
            BigDecimal remaining = order.getFinalAmount().subtract(actualPaid);

            order.setPaidAmount(actualPaid);
            order.setRemainingAmount(remaining);
            
            orderRepository.save(order);

            
            sendOrderNotificationToAdmin(order, true);
            if (order.getUser() != null && order.getUser().getEmail() != null) {
                emailService.sendOrderConfirmation(order.getUser().getEmail(), order);
            }
        } 
        
        else if (order.getStatus() == OrderStatus.PENDING) {
            order.setStatus(OrderStatus.CONFIRMED); 
            
            
            order.setPaidAmount(order.getFinalAmount()); 
            order.setRemainingAmount(BigDecimal.ZERO);   
            
            orderRepository.save(order);

            
            sendOrderNotificationToAdmin(order, true);
            if (order.getUser() != null && order.getUser().getEmail() != null) {
                emailService.sendOrderConfirmation(order.getUser().getEmail(), order);
            }
        }
    }


    @Transactional
    public void cancelMyOrder(Long orderId) {
        
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn hàng!"));

        
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new RuntimeException("Lỗi xác thực user"));

        if (!order.getUser().getId().equals(currentUser.getId())) {
            throw new RuntimeException("Bạn không có quyền hủy đơn hàng này!");
        }

        
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new RuntimeException("Chỉ có thể hủy đơn hàng khi ở trạng thái Chờ xử lý!");
        }

        
        for (OrderItem item : order.getItems()) {
            Product product = item.getProduct();
            if (product != null) {
                product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
                productRepository.save(product);
            }
        }

        
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);
    }
}