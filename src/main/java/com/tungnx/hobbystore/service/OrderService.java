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
    private EmailService emailService; // <--- Inject thêm cái này
    
    @Autowired
    private UserRepository userRepository;

    // @Transactional: Nếu có lỗi xảy ra ở bất kỳ dòng nào, 
    // mọi thay đổi Database (trừ kho) sẽ bị rollback (quay lại từ đầu).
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
            // 1. Tìm sản phẩm
            Product product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> new RuntimeException("Sản phẩm không tồn tại!"));

            // 2. Kiểm tra tồn kho (Logic quan trọng)
            if (product.getStockQuantity() < itemRequest.getQuantity()) {
                throw new RuntimeException("Sản phẩm " + product.getSku() + " không đủ hàng!");
            }

            // 3. Trừ tồn kho
            product.setStockQuantity(product.getStockQuantity() - itemRequest.getQuantity());
            productRepository.save(product);

            // 4. Tạo OrderItem
            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setQuantity(itemRequest.getQuantity());
            
            // Snapshot giá và tên tại thời điểm mua (để sau này tăng giá không bị sai lịch sử)
            orderItem.setPriceAtPurchase(product.getPriceVnd());
            // Lấy tên tiếng Việt làm snapshot (giả sử lấy phần tử đầu tiên)
            orderItem.setProductNameSnapshot(product.getTranslations().isEmpty() 
                ? "Unknown" : product.getTranslations().get(0).getName());

            order.getItems().add(orderItem);

            // 5. Cộng dồn tiền
            BigDecimal lineTotal = product.getPriceVnd().multiply(BigDecimal.valueOf(itemRequest.getQuantity()));
            totalAmount = totalAmount.add(lineTotal);
        }
        order.setTotalAmount(totalAmount);
        order.setFinalAmount(totalAmount);
        
        // Lưu Order (Sẽ tự động lưu OrderItems nhờ CascadeType.ALL)
        Order savedOrder = orderRepository.save(order);

        // Lấy email khách hàng (từ User ID hoặc từ request nếu mua guest)
        // Giả sử request có trường email hoặc lấy từ User trong DB
        String customerEmail = "khachhang@gmail.com"; // Demo hardcode, bạn hãy lấy từ DB
        
        // Gửi email xác nhận (Bất đồng bộ)
        emailService.sendOrderConfirmation(customerEmail, savedOrder);

        return savedOrder;
    }

    public Page<OrderHistoryDTO> getMyOrders(Pageable pageable) {
        // 1. Lấy username của người đang đăng nhập từ Security Context
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        
        // 2. Tìm User trong DB để lấy ID
        User user = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng!"));

        // 3. Query DB lấy danh sách đơn hàng của user đó
        Page<Order> orders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId(), pageable);

        // 4. Convert Entity sang DTO
        return orders.map(order -> {
            OrderHistoryDTO dto = new OrderHistoryDTO();
            dto.setId(order.getId());
            dto.setCreatedAt(order.getCreatedAt());
            dto.setFinalAmount(order.getFinalAmount());
            dto.setStatus(order.getStatus().toString());
            dto.setRecipientName(order.getRecipientName());

            // Xử lý lấy sản phẩm đầu tiên làm đại diện
            if (!order.getItems().isEmpty()) {
                OrderItem firstItem = order.getItems().get(0);
                dto.setFirstProductName(firstItem.getProductNameSnapshot());
                dto.setTotalItems(order.getItems().size());
                
                // Nếu bạn có lưu ảnh snapshot thì lấy, không thì null hoặc query lại product
                // Ở đây giả sử bạn muốn lấy nhanh
                 dto.setFirstProductImage(null); 
            }
            return dto;
        });
    }

    public OrderDetailDTO getOrderDetail(Long orderId) {
        // 1. Tìm đơn hàng
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn hàng!"));

        // 2. Lấy thông tin người đang đăng nhập
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new RuntimeException("Lỗi xác thực user"));

        // 3. [QUAN TRỌNG] Kiểm tra quyền (Security Check)
        // Nếu User ID của đơn hàng KHÁC User ID đang đăng nhập -> CẤM
        // (Trừ khi người đăng nhập là ADMIN thì được xem hết)
        boolean isAdmin = currentUser.getRoles().stream()
                .anyMatch(r -> r.getName().equals("ROLE_ADMIN"));
        
        if (!order.getUser().getId().equals(currentUser.getId()) && !isAdmin) {
            throw new RuntimeException("Bạn không có quyền xem đơn hàng này!");
        }

        // 4. Convert Entity -> DTO
        OrderDetailDTO dto = new OrderDetailDTO();
        dto.setId(order.getId());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setStatus(order.getStatus().toString());
        dto.setRecipientName(order.getRecipientName());
        dto.setRecipientPhone(order.getRecipientPhone());
        dto.setShippingAddress(order.getShippingAddress());
        dto.setPaymentMethod(order.getPaymentMethod()); // Cần đảm bảo Entity có getter này
        dto.setFinalAmount(order.getFinalAmount());
        
        // Map danh sách items
        List<OrderDetailDTO.OrderItemDetailDTO> itemDTOs = order.getItems().stream().map(item -> {
            OrderDetailDTO.OrderItemDetailDTO itemDto = new OrderDetailDTO.OrderItemDetailDTO();
            itemDto.setProductId(item.getProduct() != null ? item.getProduct().getId() : null);
            itemDto.setProductName(item.getProductNameSnapshot()); // Lấy tên snapshot
            itemDto.setQuantity(item.getQuantity());
            itemDto.setPrice(item.getPriceAtPurchase());
            itemDto.setSubTotal(item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity())));
            return itemDto;
        }).toList(); // Java 16+ dùng .toList(), thấp hơn dùng .collect(Collectors.toList())

        dto.setItems(itemDTOs);
        return dto;
    }

    public Order updateOrderStatus(Long orderId, String newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        // Validate logic chuyển trạng thái (State Machine đơn giản)
        // Ví dụ: Đơn đã Hủy thì không được duyệt lại
        if ("CANCELLED".equals(order.getStatus())) {
            throw new RuntimeException("Không thể cập nhật đơn hàng đã hủy");
        }

        order.setStatus(OrderStatus.valueOf(newStatus));
        
        // Nếu chuyển sang COMPLETED -> Có thể cộng điểm thưởng cho User tại đây
        
        return orderRepository.save(order);
    }

}