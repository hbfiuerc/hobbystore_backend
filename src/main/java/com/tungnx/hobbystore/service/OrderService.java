package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.tungnx.hobbystore.config.VnPaySettings;
import com.tungnx.hobbystore.dto.AdminOrderSummaryDTO;
import com.tungnx.hobbystore.dto.OrderDetailDTO;
import com.tungnx.hobbystore.dto.OrderHistoryDTO;
import com.tungnx.hobbystore.dto.OrderRequest;
import com.tungnx.hobbystore.dto.PaymentAttemptDTO;
import com.tungnx.hobbystore.dto.PreorderTrackingDTO;
import com.tungnx.hobbystore.entity.Cart;
import com.tungnx.hobbystore.entity.CartItem;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.OrderItem;
import com.tungnx.hobbystore.entity.PaymentAttempt;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.enums.PaymentAttemptStatus;
import com.tungnx.hobbystore.enums.PaymentStatus;
import com.tungnx.hobbystore.enums.ProductStatus;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.ForbiddenException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.CartRepository;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.PaymentAttemptRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.ProductTranslationRepository;
import com.tungnx.hobbystore.repository.ProductTranslationRepository.LocalizedName;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.service.CouponService.CouponApplication;

@Service
public class OrderService {

    private static final BigDecimal DEFAULT_DEPOSIT_RATE = new BigDecimal("0.50");
    private static final long ONLINE_PAYMENT_RESERVATION_MINUTES = 30;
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
    private final UserRepository userRepository;
    private final PaymentAttemptRepository paymentAttemptRepository;
    private final VnPaySettings vnPaySettings;
    private final ProductTranslationRepository productTranslationRepository;

    public OrderService(
            ProductRepository productRepository,
            OrderRepository orderRepository,
            CouponService couponService,
            EmailService emailService,
            CurrentUserService currentUserService,
            CartRepository cartRepository,
            SimpMessagingTemplate messagingTemplate,
            UserRepository userRepository,
            PaymentAttemptRepository paymentAttemptRepository,
            VnPaySettings vnPaySettings,
            ProductTranslationRepository productTranslationRepository) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.couponService = couponService;
        this.emailService = emailService;
        this.currentUserService = currentUserService;
        this.cartRepository = cartRepository;
        this.messagingTemplate = messagingTemplate;
        this.userRepository = userRepository;
        this.paymentAttemptRepository = paymentAttemptRepository;
        this.vnPaySettings = vnPaySettings;
        this.productTranslationRepository = productTranslationRepository;
    }

    @Transactional
    public Order createOrder(OrderRequest request) {
        User currentUser = currentUserService.requireCurrentUser();
        String paymentMethod = normalizePaymentMethod(request.getPaymentMethod());
        boolean vnpay = "VNPAY".equals(paymentMethod);
        if (vnpay) {
            vnPaySettings.requireConfigured();
        }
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

            boolean preorder = product.acceptsPreorders();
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
            orderItem.setPreorderAtPurchase(preorder);
            order.getItems().add(orderItem);
        }

        boolean depositPayment = containsPreorder && "DEPOSIT".equalsIgnoreCase(request.getPaymentOption());
        if (containsPreorder && !vnpay) {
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

        if (vnpay && paymentAmountDue.signum() > 0) {
            VnPaySettings.toGatewayAmount(paymentAmountDue);
        }

        order.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        order.setDiscountAmount(discount);
        order.setFinalAmount(finalAmount);
        order.setPaymentAmountDue(paymentAmountDue);
        order.setPaidAmount(BigDecimal.ZERO.setScale(2));
        order.setRemainingAmount(finalAmount);
        order.setStatus(depositPayment ? OrderStatus.PENDING_DEPOSIT : OrderStatus.PENDING);
        if (vnpay && paymentAmountDue.signum() > 0) {
            order.setPaymentStatus(PaymentStatus.PENDING);
            order.setReservationExpiresAt(LocalDateTime.now().plusMinutes(ONLINE_PAYMENT_RESERVATION_MINUTES));
        } else {
            order.setPaymentStatus(PaymentStatus.UNPAID);
        }

        for (OrderItem item : order.getItems()) {
            Product product = item.getProduct();
            product.setStockQuantity(product.getStockQuantity() - item.getQuantity());
        }

        if (paymentAmountDue.signum() == 0 && !"COD".equals(paymentMethod)) {
            order.setStatus(depositPayment ? OrderStatus.DEPOSITED : OrderStatus.CONFIRMED);
            order.setPaymentStatus(finalAmount.signum() == 0
                    ? PaymentStatus.PAID
                    : PaymentStatus.PARTIALLY_PAID);
            if (finalAmount.signum() == 0) order.setPaymentCompletedAt(LocalDateTime.now());
            order.setRemainingAmount(finalAmount);
        }

        Order savedOrder = orderRepository.save(order);
        if (cart != null) {
            cart.getCartItems().clear();
            cart.setEmailSent(false);
            cartRepository.save(cart);
        }

        if ("COD".equals(paymentMethod) || paymentAmountDue.signum() == 0) {
            notifyOrderCreated(savedOrder, savedOrder.getPaymentStatus() == PaymentStatus.PAID);
        }
        return savedOrder;
    }

    @Transactional(readOnly = true)
    public Page<OrderHistoryDTO> getMyOrders(Pageable pageable, String language) {
        User user = currentUserService.requireCurrentUser();
        Page<Order> orders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId(), pageable);
        Function<OrderItem, String> displayName = orderItemNames(language,
                orders.stream().flatMap(order -> order.getItems().stream().limit(1)));
        return orders.map(order -> toHistoryDto(order, displayName));
    }

    @Transactional(readOnly = true)
    public OrderDetailDTO getOrderDetail(Long orderId, String language) {
        User currentUser = currentUserService.requireCurrentUser();
        Order order = getOrder(orderId);
        requireOwnerOrStaff(order, currentUser);
        return toDetailDto(order, orderItemNames(language, order.getItems().stream()));
    }

    @Transactional(readOnly = true)
    public OrderDetailDTO getAdminOrderDetail(Long orderId) {
        return toDetailDto(getOrder(orderId), OrderItem::getProductNameSnapshot);
    }

    @Transactional(readOnly = true)
    public List<PaymentAttemptDTO> getAdminPaymentAttempts(Long orderId) {
        if (!orderRepository.existsById(orderId)) {
            throw new NotFoundException("Không tìm thấy đơn hàng");
        }
        return paymentAttemptRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .map(this::toPaymentAttemptDto)
                .toList();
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
        return updateOrderStatus(orderId, newStatusValue, null);
    }

    @Transactional
    public Order updateOrderStatus(Long orderId, String newStatusValue, String deliveryRefusalReason) {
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
        if ("VNPAY".equals(order.getPaymentMethod())
                && (newStatus == OrderStatus.CONFIRMED || newStatus == OrderStatus.DEPOSITED)
                && paymentStatus(order) != PaymentStatus.PAID
                && paymentStatus(order) != PaymentStatus.PARTIALLY_PAID) {
            throw new BadRequestException("Không thể xác nhận đơn VNPay khi cổng thanh toán chưa ghi nhận tiền");
        }
        if (newStatus == OrderStatus.CANCELLED) {
            if (safe(order.getPaidAmount()).signum() > 0) {
                throw new BadRequestException("Đơn đã thanh toán cần thực hiện quy trình hoàn tiền trước khi hủy");
            }
            cancelOrder(order);
        } else if (newStatus == OrderStatus.DELIVERY_REFUSED) {
            return recordDeliveryRefusal(order, deliveryRefusalReason);
        } else {
            order.setStatus(newStatus);
            if (newStatus == OrderStatus.COMPLETED) {
                recordRemainingAmountCollected(order);
            }
        }
        return orderRepository.save(order);
    }

    private Order recordDeliveryRefusal(Order order, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BadRequestException("Cần nhập lý do khách không nhận hàng");
        }
        if (order.getUser() == null) {
            throw new BadRequestException("Đơn hàng không gắn với tài khoản nên không thể ghi nhận vi phạm");
        }

        order.setStatus(OrderStatus.DELIVERY_REFUSED);
        order.setDeliveryRefusalReason(reason.trim());
        order.setDeliveryRefusedAt(LocalDateTime.now());
        Order savedOrder = orderRepository.saveAndFlush(order);

        User user = userRepository.findByIdForUpdate(order.getUser().getId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản đặt hàng"));
        long refusalCount = orderRepository.countByUserIdAndStatus(user.getId(), OrderStatus.DELIVERY_REFUSED);

        if (refusalCount >= 4) {
            user.setEnabled(false);
            user.setLockReason("Tự động khóa sau 4 lần không nhận hàng");
            user.setLockedAt(LocalDateTime.now());
            userRepository.save(user);
            notifyUserRisk(user, refusalCount, true);
        } else if (refusalCount == 3) {
            notifyUserRisk(user, refusalCount, false);
        }
        return savedOrder;
    }

    private void notifyUserRisk(User user, long refusalCount, boolean locked) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("type", locked ? "USER_AUTO_LOCKED" : "USER_RISK_WARNING");
        payload.put("userId", user.getId());
        payload.put("username", user.getUsername());
        payload.put("refusalCount", refusalCount);
        payload.put("message", locked
                ? "Tài khoản @" + user.getUsername() + " đã tự động bị khóa sau 4 lần không nhận hàng"
                : "Tài khoản @" + user.getUsername() + " đã có 3 lần không nhận hàng");
        payload.put("time", LocalTime.now().toString());
        messagingTemplate.convertAndSend("/topic/admin-notifications", payload);
    }

    @Transactional
    public PaymentPreparation prepareVnpayPayment(Long orderId) {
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
        if (order.getReservationExpiresAt() == null
                || !order.getReservationExpiresAt().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Thời gian giữ hàng đã hết. Vui lòng tạo đơn hàng mới");
        }
        order.setPaymentStatus(PaymentStatus.PENDING);
        orderRepository.save(order);
        return new PaymentPreparation(order.getId(), amount, order.getReservationExpiresAt());
    }

    @Transactional
    public PaymentCallbackResult applyVnpayResult(PaymentCallbackData data) {
        PaymentAttempt reference = paymentAttemptRepository.findByTransactionReference(data.transactionReference())
                .orElse(null);
        if (reference == null) {
            return PaymentCallbackResult.notFound();
        }

        Order order = getOrderForUpdate(reference.getOrder().getId());
        PaymentAttempt attempt = paymentAttemptRepository
                .findByTransactionReferenceForUpdate(data.transactionReference())
                .orElse(null);
        if (attempt == null) {
            return PaymentCallbackResult.notFound();
        }

        if (attempt.getAmount().compareTo(data.amount()) != 0) {
            return PaymentCallbackResult.amountMismatch();
        }
        if (attempt.getStatus() == PaymentAttemptStatus.SUCCEEDED
                || attempt.getStatus() == PaymentAttemptStatus.FAILED
                || attempt.getStatus() == PaymentAttemptStatus.REQUIRES_REVIEW) {
            return PaymentCallbackResult.alreadyProcessed(attempt.getStatus() == PaymentAttemptStatus.SUCCEEDED);
        }

        copyProviderResult(attempt, data);
        if (!data.successful()) {
            attempt.setStatus(PaymentAttemptStatus.FAILED);
            attempt.setProcessedAt(LocalDateTime.now());
            if (USER_CANCELLABLE.contains(order.getStatus()) && safe(order.getPaidAmount()).signum() == 0) {
                order.setPaymentStatus(PaymentStatus.FAILED);
            }
            paymentAttemptRepository.save(attempt);
            orderRepository.save(order);
            return PaymentCallbackResult.processed(false);
        }

        if (!USER_CANCELLABLE.contains(order.getStatus())
                || paymentStatus(order) == PaymentStatus.PAID
                || paymentStatus(order) == PaymentStatus.REFUND_PENDING
                || safe(order.getPaidAmount()).add(attempt.getAmount()).compareTo(safe(order.getFinalAmount())) > 0) {
            attempt.setStatus(PaymentAttemptStatus.REQUIRES_REVIEW);
            attempt.setProcessedAt(LocalDateTime.now());
            order.setPaidAmount(safe(order.getPaidAmount()).add(attempt.getAmount()));
            order.setPaymentStatus(PaymentStatus.REFUND_PENDING);
            order.setPaymentTxnRef(attempt.getTransactionReference());
            paymentAttemptRepository.save(attempt);
            orderRepository.save(order);
            notifyPaymentReview(order, attempt);
            return PaymentCallbackResult.processed(true);
        }

        BigDecimal totalPaid = safe(order.getPaidAmount()).add(attempt.getAmount());
        order.setPaidAmount(totalPaid);
        order.setRemainingAmount(safe(order.getFinalAmount()).subtract(totalPaid).max(BigDecimal.ZERO));
        order.setPaymentStatus(totalPaid.compareTo(safe(order.getFinalAmount())) >= 0
                ? PaymentStatus.PAID
                : PaymentStatus.PARTIALLY_PAID);
        order.setPaymentCompletedAt(LocalDateTime.now());
        order.setPaymentTxnRef(attempt.getTransactionReference());
        order.setReservationExpiresAt(null);
        order.setStatus(order.getStatus() == OrderStatus.PENDING_DEPOSIT
                ? OrderStatus.DEPOSITED
                : OrderStatus.CONFIRMED);

        attempt.setStatus(PaymentAttemptStatus.SUCCEEDED);
        attempt.setProcessedAt(LocalDateTime.now());
        cancelOtherPendingAttempts(order.getId(), attempt.getId());
        paymentAttemptRepository.save(attempt);
        orderRepository.save(order);
        notifyOrderCreated(order, true);
        return PaymentCallbackResult.processed(true);
    }

    @Transactional(readOnly = true)
    public OrderPaymentStatus getMyOrderPaymentStatus(Long orderId) {
        User currentUser = currentUserService.requireCurrentUser();
        Order order = getOrder(orderId);
        if (order.getUser() == null || !order.getUser().getId().equals(currentUser.getId())) {
            throw new ForbiddenException("Bạn không có quyền xem thanh toán của đơn hàng này");
        }
        return toPaymentStatus(order);
    }

    @Transactional
    public void expirePendingPayment(Long orderId, LocalDateTime now) {
        Order order = getOrderForUpdate(orderId);
        if (!USER_CANCELLABLE.contains(order.getStatus())
                || safe(order.getPaidAmount()).signum() > 0
                || order.getReservationExpiresAt() == null
                || order.getReservationExpiresAt().isAfter(now)) {
            return;
        }
        paymentAttemptRepository.findByOrderIdAndStatus(orderId, PaymentAttemptStatus.PENDING)
                .forEach(attempt -> {
                    attempt.setStatus(PaymentAttemptStatus.EXPIRED);
                    attempt.setProcessedAt(now);
                });
        cancelOrder(order);
        order.setPaymentStatus(PaymentStatus.EXPIRED);
        orderRepository.save(order);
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
        paymentAttemptRepository.findByOrderIdAndStatus(order.getId(), PaymentAttemptStatus.PENDING)
                .forEach(attempt -> {
                    attempt.setStatus(PaymentAttemptStatus.CANCELLED);
                    attempt.setProcessedAt(LocalDateTime.now());
                });
        order.setStatus(OrderStatus.CANCELLED);
        order.setReservationExpiresAt(null);
        if (safe(order.getPaidAmount()).signum() == 0) {
            order.setPaymentStatus(PaymentStatus.CANCELLED);
        }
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
        if (!Set.of("COD", "VNPAY").contains(normalized)) {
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

    private Function<OrderItem, String> orderItemNames(String language, Stream<OrderItem> items) {
        if (!"vi".equals(language) && !"ja".equals(language)) {
            return OrderItem::getProductNameSnapshot;
        }

        Set<Long> productIds = items.map(this::orderItemProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> names = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (LocalizedName translation : productTranslationRepository.findNames(productIds, language)) {
                if (StringUtils.hasText(translation.getName())) {
                    names.put(translation.getProductId(), translation.getName().strip());
                }
            }
        }
        return item -> names.get(orderItemProductId(item));
    }

    private Long orderItemProductId(OrderItem item) {
        return item.getProduct() == null ? null : item.getProduct().getId();
    }

    private OrderHistoryDTO toHistoryDto(Order order, Function<OrderItem, String> displayName) {
        OrderHistoryDTO dto = new OrderHistoryDTO();
        dto.setId(order.getId());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setFinalAmount(order.getFinalAmount());
        dto.setStatus(order.getStatus().name());
        dto.setRecipientName(order.getRecipientName());
        dto.setTotalItems(order.getItems().stream().mapToInt(OrderItem::getQuantity).sum());
        if (!order.getItems().isEmpty()) {
            OrderItem first = order.getItems().get(0);
            dto.setFirstProductName(displayName.apply(first));
            dto.setFirstProductImage(productImage(first.getProduct()));
        }
        return dto;
    }

    private OrderDetailDTO toDetailDto(Order order, Function<OrderItem, String> displayName) {
        OrderDetailDTO dto = new OrderDetailDTO();
        dto.setId(order.getId());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setStatus(order.getStatus().name());
        dto.setDeliveryRefusalReason(order.getDeliveryRefusalReason());
        dto.setDeliveryRefusedAt(order.getDeliveryRefusedAt());
        dto.setRecipientName(order.getRecipientName());
        dto.setRecipientPhone(order.getRecipientPhone());
        dto.setShippingAddress(order.getShippingAddress());
        dto.setPaymentMethod(order.getPaymentMethod());
        dto.setPaymentStatus(paymentStatus(order).name());
        dto.setPaymentAmountDue(order.getPaymentAmountDue());
        dto.setPaymentCompletedAt(order.getPaymentCompletedAt());
        dto.setReservationExpiresAt(order.getReservationExpiresAt());
        dto.setCanRetryPayment(canRetryPayment(order, LocalDateTime.now()));
        dto.setTotalAmount(order.getTotalAmount());
        dto.setFinalAmount(order.getFinalAmount());
        dto.setPaidAmount(order.getPaidAmount());
        dto.setRemainingAmount(order.getRemainingAmount());
        dto.setCouponCode(order.getCouponCode());
        dto.setDiscountAmount(order.getDiscountAmount());
        dto.setItems(order.getItems().stream().map(item -> {
            OrderDetailDTO.OrderItemDetailDTO itemDto = new OrderDetailDTO.OrderItemDetailDTO();
            itemDto.setId(item.getId());
            itemDto.setProductId(orderItemProductId(item));
            itemDto.setProductSku(item.getProduct() == null ? null : item.getProduct().getSku());
            itemDto.setProductName(displayName.apply(item));
            itemDto.setProductImage(productImage(item.getProduct()));
            itemDto.setQuantity(item.getQuantity());
            itemDto.setPrice(item.getPriceAtPurchase());
            itemDto.setSubTotal(item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity())));
            itemDto.setPreorder(item.tracksPreorder());
            if (item.getPreorderBatch() != null) {
                itemDto.setPreorderBatch(PreorderTrackingDTO.from(item.getPreorderBatch()));
            }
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
                paymentStatus(order).name(),
                order.getUser() == null ? null : order.getUser().getUsername());
    }

    private PaymentAttemptDTO toPaymentAttemptDto(PaymentAttempt attempt) {
        return new PaymentAttemptDTO(
                attempt.getId(),
                attempt.getProvider(),
                attempt.getTransactionReference(),
                attempt.getAmount(),
                attempt.getStatus().name(),
                attempt.getProviderTransactionNo(),
                attempt.getResponseCode(),
                attempt.getTransactionStatus(),
                attempt.getBankCode(),
                attempt.getCardType(),
                attempt.getCreatedAt(),
                attempt.getExpiresAt(),
                attempt.getPayDate(),
                attempt.getProcessedAt());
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
            order.getItems().size();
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

    private void notifyPaymentReview(Order order, PaymentAttempt attempt) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("type", "PAYMENT_REVIEW_REQUIRED");
        payload.put("orderId", order.getId());
        payload.put("transactionReference", attempt.getTransactionReference());
        payload.put("amount", attempt.getAmount());
        payload.put("message", "Giao dịch đến sau khi đơn đã được xử lý; cần kiểm tra và hoàn tiền nếu cần");
        payload.put("time", LocalTime.now().toString());
        messagingTemplate.convertAndSend("/topic/admin-notifications", payload);
    }

    private void recordRemainingAmountCollected(Order order) {
        BigDecimal finalAmount = safe(order.getFinalAmount());
        order.setPaidAmount(finalAmount);
        order.setRemainingAmount(BigDecimal.ZERO.setScale(2));
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaymentCompletedAt(LocalDateTime.now());
    }

    private void copyProviderResult(PaymentAttempt attempt, PaymentCallbackData data) {
        attempt.setProviderTransactionNo(data.providerTransactionNo());
        attempt.setResponseCode(data.responseCode());
        attempt.setTransactionStatus(data.transactionStatus());
        attempt.setBankCode(data.bankCode());
        attempt.setCardType(data.cardType());
        attempt.setPayDate(data.payDate());
    }

    private void cancelOtherPendingAttempts(Long orderId, Long successfulAttemptId) {
        paymentAttemptRepository.findByOrderIdAndStatus(orderId, PaymentAttemptStatus.PENDING)
                .stream()
                .filter(attempt -> !attempt.getId().equals(successfulAttemptId))
                .forEach(attempt -> {
                    attempt.setStatus(PaymentAttemptStatus.CANCELLED);
                    attempt.setProcessedAt(LocalDateTime.now());
                });
    }

    private boolean canRetryPayment(Order order, LocalDateTime now) {
        return "VNPAY".equals(order.getPaymentMethod())
                && USER_CANCELLABLE.contains(order.getStatus())
                && safe(order.getPaymentAmountDue()).signum() > 0
                && order.getReservationExpiresAt() != null
                && order.getReservationExpiresAt().isAfter(now)
                && safe(order.getPaidAmount()).signum() == 0;
    }

    private OrderPaymentStatus toPaymentStatus(Order order) {
        return new OrderPaymentStatus(
                order.getId(),
                order.getStatus().name(),
                paymentStatus(order).name(),
                safe(order.getPaidAmount()),
                safe(order.getRemainingAmount()),
                order.getReservationExpiresAt(),
                canRetryPayment(order, LocalDateTime.now()));
    }

    private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private PaymentStatus paymentStatus(Order order) {
        if (order.getPaymentStatus() != null) return order.getPaymentStatus();
        BigDecimal paid = safe(order.getPaidAmount());
        BigDecimal total = safe(order.getFinalAmount());
        if (total.signum() > 0 && paid.compareTo(total) >= 0) return PaymentStatus.PAID;
        if (paid.signum() > 0) return PaymentStatus.PARTIALLY_PAID;
        if ("VNPAY".equals(order.getPaymentMethod()) && USER_CANCELLABLE.contains(order.getStatus())) {
            return PaymentStatus.PENDING;
        }
        return PaymentStatus.UNPAID;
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
        transitions.put(OrderStatus.SHIPPING_USER, EnumSet.of(
                OrderStatus.COMPLETED, OrderStatus.DELIVERY_REFUSED));
        transitions.put(OrderStatus.DELIVERY_REFUSED, EnumSet.noneOf(OrderStatus.class));
        transitions.put(OrderStatus.COMPLETED, EnumSet.noneOf(OrderStatus.class));
        transitions.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
        return transitions;
    }

    public record PaymentPreparation(Long orderId, BigDecimal amount, LocalDateTime reservationExpiresAt) {
    }

    public record PaymentCallbackData(
            String transactionReference,
            BigDecimal amount,
            boolean successful,
            String providerTransactionNo,
            String responseCode,
            String transactionStatus,
            String bankCode,
            String cardType,
            LocalDateTime payDate) {
    }

    public enum PaymentCallbackOutcome {
        PROCESSED,
        ALREADY_PROCESSED,
        NOT_FOUND,
        AMOUNT_MISMATCH
    }

    public record PaymentCallbackResult(
            PaymentCallbackOutcome outcome,
            boolean paymentSuccessful) {

        static PaymentCallbackResult processed(boolean successful) {
            return new PaymentCallbackResult(PaymentCallbackOutcome.PROCESSED, successful);
        }

        static PaymentCallbackResult alreadyProcessed(boolean successful) {
            return new PaymentCallbackResult(PaymentCallbackOutcome.ALREADY_PROCESSED, successful);
        }

        static PaymentCallbackResult notFound() {
            return new PaymentCallbackResult(PaymentCallbackOutcome.NOT_FOUND, false);
        }

        static PaymentCallbackResult amountMismatch() {
            return new PaymentCallbackResult(PaymentCallbackOutcome.AMOUNT_MISMATCH, false);
        }
    }

    public record OrderPaymentStatus(
            Long orderId,
            String orderStatus,
            String paymentStatus,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            LocalDateTime reservationExpiresAt,
            boolean canRetry) {
    }
}
