package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.tungnx.hobbystore.dto.AdminOrderSummaryDTO;
import com.tungnx.hobbystore.dto.OrderDetailDTO;
import com.tungnx.hobbystore.dto.OrderHistoryDTO;
import com.tungnx.hobbystore.dto.OrderRequest;
import com.tungnx.hobbystore.entity.Cart;
import com.tungnx.hobbystore.entity.CartItem;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.OrderItem;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.enums.ProductStatus;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.ForbiddenException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.CartRepository;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.service.CouponService.CouponApplication;

@Service
public class OrderService {

    private static final BigDecimal DEFAULT_DEPOSIT_RATE = new BigDecimal("0.50");
    private static final Set<OrderStatus> USER_CANCELLABLE =
            EnumSet.of(OrderStatus.PENDING, OrderStatus.PENDING_DEPOSIT);
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = buildTransitions();

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final CouponService couponService;
    private final EmailService emailService;
    private final CurrentUserService currentUserService;
    private final CartRepository cartRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public OrderService(
            ProductRepository productRepository,
            OrderRepository orderRepository,
            CouponService couponService,
            EmailService emailService,
            CurrentUserService currentUserService,
            CartRepository cartRepository,
            SimpMessagingTemplate messagingTemplate) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.couponService = couponService;
        this.emailService = emailService;
        this.currentUserService = currentUserService;
        this.cartRepository = cartRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public Order createOrder(OrderRequest request) {
        User currentUser = currentUserService.requireCurrentUser();
        String paymentMethod = normalizePaymentMethod(request.getPaymentMethod());
        Cart cart = null;
        Map<Long, Integer> requestedQuantities = new TreeMap<>();

        if (request.getItems() != null && !request.getItems().isEmpty()) {
            for (OrderRequest.OrderItemRequest item : request.getItems()) {
                addQuantity(requestedQuantities, item.getProductId(), item.getQuantity());
            }
        } else {
            cart = cartRepository.findByUserId(currentUser.getId())
                    .orElseThrow(() -> new BadRequestException("Giỏ hàng của bạn đang trống"));
            for (CartItem item : cart.getCartItems()) {
                addQuantity(requestedQuantities, item.getProduct().getId(), item.getQuantity());
            }
        }

        if (requestedQuantities.isEmpty()) {
            throw new BadRequestException("Giỏ hàng trống");
        }

        Order order = new Order();
        order.setUser(currentUser);
        order.setRecipientName(request.getRecipientName().trim());
        order.setRecipientPhone(request.getPhone().trim());
        order.setShippingAddress(request.getAddress().trim());
        order.setPaymentMethod(paymentMethod);

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal amountDueBeforeDiscount = BigDecimal.ZERO;
        boolean containsPreorder = false;

        for (Map.Entry<Long, Integer> entry : requestedQuantities.entrySet()) {
            Product product = productRepository.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new NotFoundException("Sản phẩm không tồn tại: " + entry.getKey()));
            int quantity = entry.getValue();
            validatePurchasable(product, quantity);

            boolean preorder = isPreorder(product);
            containsPreorder |= preorder;
            BigDecimal lineTotal = product.getPriceVnd().multiply(BigDecimal.valueOf(quantity));
            totalAmount = totalAmount.add(lineTotal);

            BigDecimal lineDue = preorder && "DEPOSIT".equalsIgnoreCase(request.getPaymentOption())
                    ? depositPerItem(product).multiply(BigDecimal.valueOf(quantity))
                    : lineTotal;
            amountDueBeforeDiscount = amountDueBeforeDiscount.add(lineDue);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setQuantity(quantity);
            orderItem.setPriceAtPurchase(product.getPriceVnd());
            orderItem.setProductNameSnapshot(productName(product));
            order.getItems().add(orderItem);
        }

        boolean depositPayment = containsPreorder && "DEPOSIT".equalsIgnoreCase(request.getPaymentOption());
        if (containsPreorder && !"VNPAY".equals(paymentMethod)) {
            throw new BadRequestException("Đơn có sản phẩm pre-order phải thanh toán qua VNPay");
        }

        BigDecimal discount = BigDecimal.ZERO;
        if (StringUtils.hasText(request.getCouponCode())) {
            CouponApplication application = couponService.consume(request.getCouponCode(), totalAmount);
            order.setCoupon(application.coupon());
            order.setCouponCode(application.coupon().getCode());
            discount = application.discountAmount();
        }

        BigDecimal finalAmount = totalAmount.subtract(discount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal paymentAmountDue = amountDueBeforeDiscount.subtract(discount)
                .max(BigDecimal.ZERO)
                .min(finalAmount)
                .setScale(2, RoundingMode.HALF_UP);

        order.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        order.setDiscountAmount(discount);
        order.setFinalAmount(finalAmount);
        order.setPaymentAmountDue(paymentAmountDue);
        order.setPaidAmount(BigDecimal.ZERO.setScale(2));
        order.setRemainingAmount(finalAmount);
        order.setStatus(depositPayment ? OrderStatus.PENDING_DEPOSIT : OrderStatus.PENDING);

        for (OrderItem item : order.getItems()) {
            Product product = item.getProduct();
            product.setStockQuantity(product.getStockQuantity() - item.getQuantity());
        }

        if (paymentAmountDue.signum() == 0 && !"COD".equals(paymentMethod)) {
            order.setStatus(depositPayment ? OrderStatus.DEPOSITED : OrderStatus.CONFIRMED);
            order.setRemainingAmount(finalAmount);
        }

        Order savedOrder = orderRepository.save(order);
        if (cart != null) {
            cart.getCartItems().clear();
            cart.setEmailSent(false);
            cartRepository.save(cart);
        }

        if ("COD".equals(paymentMethod) || paymentAmountDue.signum() == 0) {
            notifyOrderCreated(savedOrder, paymentAmountDue.signum() == 0);
        }
        return savedOrder;
    }

    @Transactional(readOnly = true)
    public Page<OrderHistoryDTO> getMyOrders(Pageable pageable) {
        User user = currentUserService.requireCurrentUser();
        return orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId(), pageable)
                .map(this::toHistoryDto);
    }

    @Transactional(readOnly = true)
    public OrderDetailDTO getOrderDetail(Long orderId) {
        User currentUser = currentUserService.requireCurrentUser();
        Order order = getOrder(orderId);
        requireOwnerOrStaff(order, currentUser);
        return toDetailDto(order);
    }

    @Transactional(readOnly = true)
    public OrderDetailDTO getAdminOrderDetail(Long orderId) {
        return toDetailDto(getOrder(orderId));
    }

    @Transactional(readOnly = true)
    public Page<AdminOrderSummaryDTO> getAdminOrders(String keyword, Pageable pageable) {
        Page<Order> orders = StringUtils.hasText(keyword)
                ? orderRepository.searchOrders(keyword.trim(), pageable)
                : orderRepository.findAll(pageable);
        return orders.map(this::toAdminSummaryDto);
    }

    @Transactional(readOnly = true)
    public List<AdminOrderSummaryDTO> getPendingOrders() {
        return orderRepository.findPendingOrders().stream().map(this::toAdminSummaryDto).toList();
    }

    @Transactional
    public Order updateOrderStatus(Long orderId, String newStatusValue) {
        Order order = getOrderForUpdate(orderId);
        OrderStatus newStatus;
        try {
            newStatus = OrderStatus.valueOf(newStatusValue.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException ex) {
            throw new BadRequestException("Trạng thái đơn hàng không hợp lệ");
        }

        if (order.getStatus() == newStatus) {
            return order;
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(order.getStatus(), Set.of()).contains(newStatus)) {
            throw new BadRequestException(
                    "Không thể chuyển trạng thái từ " + order.getStatus() + " sang " + newStatus);
        }
        if (newStatus == OrderStatus.CANCELLED) {
            if (safe(order.getPaidAmount()).signum() > 0) {
                throw new BadRequestException("Đơn đã thanh toán cần thực hiện quy trình hoàn tiền trước khi hủy");
            }
            cancelOrder(order);
        } else {
            order.setStatus(newStatus);
        }
        return orderRepository.save(order);
    }

    @Transactional
    public PaymentPreparation prepareVnpayPayment(Long orderId, String transactionReference) {
        User currentUser = currentUserService.requireCurrentUser();
        Order order = getOrderForUpdate(orderId);
        if (!order.getUser().getId().equals(currentUser.getId())) {
            throw new ForbiddenException("Bạn không có quyền thanh toán đơn hàng này");
        }
        if (!"VNPAY".equals(order.getPaymentMethod())) {
            throw new BadRequestException("Đơn hàng không sử dụng phương thức VNPay");
        }
        if (order.getStatus() != OrderStatus.PENDING && order.getStatus() != OrderStatus.PENDING_DEPOSIT) {
            throw new BadRequestException("Đơn hàng không ở trạng thái chờ thanh toán");
        }
        BigDecimal amount = safe(order.getPaymentAmountDue());
        if (amount.signum() <= 0) {
            throw new BadRequestException("Đơn hàng không còn số tiền cần thanh toán");
        }
        order.setPaymentTxnRef(transactionReference);
        orderRepository.save(order);
        return new PaymentPreparation(order.getId(), transactionReference, amount);
    }

    @Transactional
    public void confirmOrderPayment(Long orderId) {
        Order order = getOrderForUpdate(orderId);
        if (order.getStatus() != OrderStatus.PENDING && order.getStatus() != OrderStatus.PENDING_DEPOSIT) {
            return;
        }

        BigDecimal actualPaid = safe(order.getPaymentAmountDue());
        if (order.getStatus() == OrderStatus.PENDING_DEPOSIT) {
            order.setStatus(OrderStatus.DEPOSITED);
        } else {
            order.setStatus(OrderStatus.CONFIRMED);
        }
        order.setPaidAmount(actualPaid);
        order.setRemainingAmount(safe(order.getFinalAmount()).subtract(actualPaid).max(BigDecimal.ZERO));
        orderRepository.save(order);
        notifyOrderCreated(order, true);
    }

    @Transactional
    public void cancelFailedPayment(Long orderId) {
        Order order = getOrderForUpdate(orderId);
        if (USER_CANCELLABLE.contains(order.getStatus()) && safe(order.getPaidAmount()).signum() == 0) {
            cancelOrder(order);
            orderRepository.save(order);
        }
    }

    @Transactional
    public void cancelMyOrder(Long orderId) {
        User currentUser = currentUserService.requireCurrentUser();
        Order order = getOrderForUpdate(orderId);
        if (!order.getUser().getId().equals(currentUser.getId())) {
            throw new ForbiddenException("Bạn không có quyền hủy đơn hàng này");
        }
        if (!USER_CANCELLABLE.contains(order.getStatus())) {
            throw new BadRequestException("Chỉ có thể hủy đơn đang chờ xử lý hoặc chờ đặt cọc");
        }
        if (safe(order.getPaidAmount()).signum() > 0) {
            throw new BadRequestException("Đơn đã thanh toán cần liên hệ cửa hàng để hoàn tiền");
        }
        cancelOrder(order);
        orderRepository.save(order);
    }

    @Transactional(readOnly = true)
    public Order getInvoiceOrder(Long orderId) {
        User currentUser = currentUserService.requireCurrentUser();
        Order order = getOrder(orderId);
        requireOwnerOrStaff(order, currentUser);
        order.getItems().size();
        return order;
    }

    private void cancelOrder(Order order) {
        for (OrderItem item : order.getItems()) {
            if (item.getProduct() != null) {
                Product product = productRepository.findByIdForUpdate(item.getProduct().getId())
                        .orElse(null);
                if (product != null) {
                    product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
                }
            }
        }
        couponService.release(order.getCoupon());
        order.setStatus(OrderStatus.CANCELLED);
        order.setPaymentTxnRef(null);
    }

    private void addQuantity(Map<Long, Integer> quantities, Long productId, Integer quantity) {
        if (productId == null || quantity == null || quantity <= 0) {
            throw new BadRequestException("Sản phẩm và số lượng phải hợp lệ");
        }
        try {
            quantities.merge(productId, quantity, Math::addExact);
        } catch (ArithmeticException ex) {
            throw new BadRequestException("Số lượng sản phẩm vượt quá giới hạn");
        }
    }

    private void validatePurchasable(Product product, int quantity) {
        if (Boolean.TRUE.equals(product.getIsDeleted())) {
            throw new BadRequestException("Sản phẩm " + product.getSku() + " đã ngừng bán");
        }
        if (product.getPriceVnd() == null || product.getPriceVnd().signum() < 0) {
            throw new BadRequestException("Giá sản phẩm " + product.getSku() + " không hợp lệ");
        }
        if (product.getStockQuantity() == null || product.getStockQuantity() < quantity) {
            throw new BadRequestException("Sản phẩm " + product.getSku() + " không đủ hàng");
        }
    }

    private boolean isPreorder(Product product) {
        return Boolean.TRUE.equals(product.getIsPreorder()) || product.getStatus() == ProductStatus.PRE_ORDER;
    }

    private BigDecimal depositPerItem(Product product) {
        BigDecimal deposit = product.getDepositAmount() != null
                ? product.getDepositAmount()
                : product.getPriceVnd().multiply(DEFAULT_DEPOSIT_RATE);
        if (deposit.signum() < 0) {
            throw new BadRequestException("Tiền cọc của sản phẩm " + product.getSku() + " không hợp lệ");
        }
        return deposit.min(product.getPriceVnd());
    }

    private String productName(Product product) {
        if (product.getTranslations() == null || product.getTranslations().isEmpty()) {
            return product.getSku();
        }
        return product.getTranslations().stream()
                .filter(t -> "vi".equalsIgnoreCase(t.getId().getLanguageCode()))
                .map(t -> t.getName())
                .findFirst()
                .orElse(product.getTranslations().get(0).getName());
    }

    private String normalizePaymentMethod(String paymentMethod) {
        String normalized = paymentMethod == null ? "" : paymentMethod.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("COD", "VNPAY", "BANK_TRANSFER").contains(normalized)) {
            throw new BadRequestException("Phương thức thanh toán không hợp lệ");
        }
        return normalized;
    }

    private Order getOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));
    }

    private Order getOrderForUpdate(Long id) {
        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));
    }

    private void requireOwnerOrStaff(Order order, User currentUser) {
        boolean staff = currentUser.getRoles().stream()
                .anyMatch(role -> "ROLE_ADMIN".equals(role.getName()) || "ROLE_STAFF".equals(role.getName()));
        if (!order.getUser().getId().equals(currentUser.getId()) && !staff) {
            throw new ForbiddenException("Bạn không có quyền xem đơn hàng này");
        }
    }

    private OrderHistoryDTO toHistoryDto(Order order) {
        OrderHistoryDTO dto = new OrderHistoryDTO();
        dto.setId(order.getId());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setFinalAmount(order.getFinalAmount());
        dto.setStatus(order.getStatus().name());
        dto.setRecipientName(order.getRecipientName());
        dto.setTotalItems(order.getItems().stream().mapToInt(OrderItem::getQuantity).sum());
        if (!order.getItems().isEmpty()) {
            OrderItem first = order.getItems().get(0);
            dto.setFirstProductName(first.getProductNameSnapshot());
            dto.setFirstProductImage(productImage(first.getProduct()));
        }
        return dto;
    }

    private OrderDetailDTO toDetailDto(Order order) {
        OrderDetailDTO dto = new OrderDetailDTO();
        dto.setId(order.getId());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setStatus(order.getStatus().name());
        dto.setRecipientName(order.getRecipientName());
        dto.setRecipientPhone(order.getRecipientPhone());
        dto.setShippingAddress(order.getShippingAddress());
        dto.setPaymentMethod(order.getPaymentMethod());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setFinalAmount(order.getFinalAmount());
        dto.setPaidAmount(order.getPaidAmount());
        dto.setRemainingAmount(order.getRemainingAmount());
        dto.setCouponCode(order.getCouponCode());
        dto.setDiscountAmount(order.getDiscountAmount());
        dto.setItems(order.getItems().stream().map(item -> {
            OrderDetailDTO.OrderItemDetailDTO itemDto = new OrderDetailDTO.OrderItemDetailDTO();
            itemDto.setProductId(item.getProduct() == null ? null : item.getProduct().getId());
            itemDto.setProductName(item.getProductNameSnapshot());
            itemDto.setProductImage(productImage(item.getProduct()));
            itemDto.setQuantity(item.getQuantity());
            itemDto.setPrice(item.getPriceAtPurchase());
            itemDto.setSubTotal(item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity())));
            return itemDto;
        }).toList());
        return dto;
    }

    private AdminOrderSummaryDTO toAdminSummaryDto(Order order) {
        return new AdminOrderSummaryDTO(
                order.getId(),
                order.getCreatedAt(),
                order.getFinalAmount(),
                order.getStatus().name(),
                order.getRecipientName(),
                order.getRecipientPhone(),
                order.getPaymentMethod(),
                order.getUser() == null ? null : order.getUser().getUsername());
    }

    private String productImage(Product product) {
        if (product == null || product.getImages() == null || product.getImages().isEmpty()) {
            return null;
        }
        return product.getImages().stream()
                .filter(image -> Boolean.TRUE.equals(image.getIsThumbnail()))
                .map(image -> image.getImageUrl())
                .findFirst()
                .orElse(product.getImages().get(0).getImageUrl());
    }

    private void notifyOrderCreated(Order order, boolean paid) {
        if (order.getUser() != null && order.getUser().getEmail() != null) {
            emailService.sendOrderConfirmation(order.getUser().getEmail(), order);
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderId", order.getId());
        payload.put("total", order.getTotalAmount());
        payload.put("method", order.getPaymentMethod());
        payload.put("isPaid", paid);
        payload.put("time", LocalTime.now().toString());
        messagingTemplate.convertAndSend("/topic/admin-notifications", payload);
    }

    private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static Map<OrderStatus, Set<OrderStatus>> buildTransitions() {
        Map<OrderStatus, Set<OrderStatus>> transitions = new EnumMap<>(OrderStatus.class);
        transitions.put(OrderStatus.PENDING, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED));
        transitions.put(OrderStatus.PENDING_DEPOSIT, EnumSet.of(OrderStatus.DEPOSITED, OrderStatus.CANCELLED));
        transitions.put(OrderStatus.CONFIRMED, EnumSet.of(
                OrderStatus.PURCHASING_JP, OrderStatus.SHIPPING_JP_VN, OrderStatus.WAREHOUSE_VN,
                OrderStatus.READY_TO_SHIP, OrderStatus.SHIPPING_USER, OrderStatus.CANCELLED));
        transitions.put(OrderStatus.DEPOSITED, EnumSet.of(
                OrderStatus.PURCHASING_JP, OrderStatus.SHIPPING_JP_VN, OrderStatus.WAREHOUSE_VN,
                OrderStatus.READY_TO_SHIP, OrderStatus.CANCELLED));
        transitions.put(OrderStatus.PURCHASING_JP, EnumSet.of(OrderStatus.SHIPPING_JP_VN, OrderStatus.CANCELLED));
        transitions.put(OrderStatus.SHIPPING_JP_VN, EnumSet.of(OrderStatus.WAREHOUSE_VN, OrderStatus.CANCELLED));
        transitions.put(OrderStatus.WAREHOUSE_VN, EnumSet.of(
                OrderStatus.READY_TO_SHIP, OrderStatus.SHIPPING_USER, OrderStatus.CANCELLED));
        transitions.put(OrderStatus.READY_TO_SHIP, EnumSet.of(OrderStatus.SHIPPING_USER, OrderStatus.CANCELLED));
        transitions.put(OrderStatus.SHIPPING_USER, EnumSet.of(OrderStatus.COMPLETED));
        transitions.put(OrderStatus.COMPLETED, EnumSet.noneOf(OrderStatus.class));
        transitions.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
        return transitions;
    }

    public record PaymentPreparation(Long orderId, String transactionReference, BigDecimal amount) {
    }
}
