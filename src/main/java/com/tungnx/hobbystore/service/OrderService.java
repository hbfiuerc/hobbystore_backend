package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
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
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.OrderItem;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.OrderStatus;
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
    private EmailService emailService; 
    
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    @Transactional
    public Order createOrder(OrderRequest request) {
        Order order = new Order();

        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng!"));
        order.setUser(currentUser);

        order.setRecipientName(request.getRecipientName());
        order.setRecipientPhone(request.getPhone());
        order.setShippingAddress(request.getAddress());
        order.setPaymentMethod(request.getPaymentMethod());
        order.setStatus(OrderStatus.PENDING);

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderRequest.OrderItemRequest itemRequest : request.getItems()) {
            Product product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> new RuntimeException("Sản phẩm không tồn tại!"));

            if (product.getStockQuantity() < itemRequest.getQuantity()) {
                throw new RuntimeException("Sản phẩm " + product.getSku() + " không đủ hàng!");
            }

            product.setStockQuantity(product.getStockQuantity() - itemRequest.getQuantity());
            productRepository.save(product);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setQuantity(itemRequest.getQuantity());
            
            orderItem.setPriceAtPurchase(product.getPriceVnd());
            orderItem.setProductNameSnapshot(product.getTranslations().isEmpty() 
                ? "Unknown" : product.getTranslations().get(0).getName());

            order.getItems().add(orderItem);

            BigDecimal lineTotal = product.getPriceVnd().multiply(BigDecimal.valueOf(itemRequest.getQuantity()));
            totalAmount = totalAmount.add(lineTotal);
        }
        order.setTotalAmount(totalAmount);
        order.setFinalAmount(totalAmount);
        
        Order savedOrder = orderRepository.save(order);

        boolean isOnlinePayment = savedOrder.getPaymentMethod() != null && 
                                 !savedOrder.getPaymentMethod().equalsIgnoreCase("COD");

        if (!isOnlinePayment) {
            // Lấy email thật từ User đang đăng nhập để gửi thư
            String customerEmail = currentUser.getEmail(); 
            if (customerEmail != null && !customerEmail.isEmpty()) {
                emailService.sendOrderConfirmation(customerEmail, savedOrder);
            }
            
            // thong báo cho Admin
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

        // Báo tín hiệu cho React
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
        
        List<OrderDetailDTO.OrderItemDetailDTO> itemDTOs = order.getItems().stream().map(item -> {
            OrderDetailDTO.OrderItemDetailDTO itemDto = new OrderDetailDTO.OrderItemDetailDTO();
            itemDto.setProductId(item.getProduct() != null ? item.getProduct().getId() : null);
            itemDto.setProductName(item.getProductNameSnapshot()); 
            itemDto.setQuantity(item.getQuantity());
            itemDto.setPrice(item.getPriceAtPurchase());
            itemDto.setSubTotal(item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity())));
            
            
            if (item.getProduct() != null && item.getProduct().getImages() != null && !item.getProduct().getImages().isEmpty()) {
                // Ưu tiên tìm ảnh được đánh dấu là Thumbnail, nếu không có thì lấy ảnh đầu tiên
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

        if (order.getStatus() == OrderStatus.PENDING) {
            //Cập nhật trạng thái
            order.setStatus(OrderStatus.CONFIRMED); 
            orderRepository.save(order);

            // Thôgn báo Admin
            sendOrderNotificationToAdmin(order, true);
            order.getItems().size(); 

            // Gửi Email 
            if (order.getUser() != null && order.getUser().getEmail() != null) {
                emailService.sendOrderConfirmation(order.getUser().getEmail(), order);
            }
        }
    }


    @Transactional
    public void cancelMyOrder(Long orderId) {
        // Tìm đơn hàng
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn hàng!"));

        // Kiểm tra quyền (Chỉ chủ nhân đơn hàng mới được hủy)
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new RuntimeException("Lỗi xác thực user"));

        if (!order.getUser().getId().equals(currentUser.getId())) {
            throw new RuntimeException("Bạn không có quyền hủy đơn hàng này!");
        }

        // Kiểm tra trạng thái (Chỉ được hủy khi PENDING)
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new RuntimeException("Chỉ có thể hủy đơn hàng khi ở trạng thái Chờ xử lý!");
        }

        // Hoàn lại số lượng tồn kho cho sản phẩm
        for (OrderItem item : order.getItems()) {
            Product product = item.getProduct();
            if (product != null) {
                product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
                productRepository.save(product);
            }
        }

        // 5. Cập nhật trạng thái thành CANCELLED
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);
    }
}