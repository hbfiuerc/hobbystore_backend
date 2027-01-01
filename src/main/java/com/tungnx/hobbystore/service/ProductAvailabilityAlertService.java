package com.tungnx.hobbystore.service;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.tungnx.hobbystore.entity.ProductAvailabilityAlert;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.ProductAvailabilityAlertRepository;
import com.tungnx.hobbystore.repository.ProductRepository;

@Service
public class ProductAvailabilityAlertService {
    private static final Logger log = LoggerFactory.getLogger(ProductAvailabilityAlertService.class);
    private final ProductAvailabilityAlertRepository alerts;
    private final ProductRepository products;
    private final CurrentUserService currentUser;
    private final EmailService email;

    public ProductAvailabilityAlertService(ProductAvailabilityAlertRepository alerts, ProductRepository products,
            CurrentUserService currentUser, EmailService email) {
        this.alerts = alerts;
        this.products = products;
        this.currentUser = currentUser;
        this.email = email;
    }

    @Transactional(readOnly = true)
    public boolean subscribed(Long productId) {
        return alerts.existsByUserIdAndProductIdAndSentAtIsNull(currentUser.requireCurrentUser().getId(), productId);
    }

    @Transactional
    public void subscribe(Long productId, String language) {
        var user = currentUser.requireCurrentUser();
        if (!StringUtils.hasText(user.getEmail())) throw new BadRequestException("Tài khoản chưa có email nhận thông báo");
        var product = products.findByIdForUpdate(productId)
                .filter(p -> !Boolean.TRUE.equals(p.getIsDeleted()))
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm"));
        var existing = alerts.findByUserIdAndProductId(user.getId(), productId);
        if (existing.isPresent() && existing.get().getSentAt() == null) return;
        if (product.availableToOrder()) throw new BadRequestException("Sản phẩm hiện đã có thể đặt mua");
        String deliveryLanguage = "ja".equals(language) ? "ja" : "vi";
        LocalDateTime now = LocalDateTime.now();
        if (existing.isPresent()) {
            existing.get().renew(deliveryLanguage, now);
        } else {
            alerts.save(new ProductAvailabilityAlert(user, product, deliveryLanguage, now));
        }
    }

    @Transactional
    public void unsubscribe(Long productId) {
        Long userId = currentUser.requireCurrentUser().getId();
        alerts.findByUserIdAndProductId(userId, productId).ifPresent(alerts::delete);
    }

    @Transactional
    public void deliver(Long alertId, LocalDateTime now) {
        var alert = alerts.findByIdForUpdate(alertId).orElse(null);
        if (alert == null || alert.getSentAt() != null || alert.getNextAttemptAt().isAfter(now)
                || !Boolean.TRUE.equals(alert.getUser().getEnabled()) || !alert.getProduct().availableToOrder()
                || !StringUtils.hasText(alert.getUser().getEmail())) return;

        var product = alert.getProduct();
        String language = alert.getLanguage();
        String name = product.getTranslations().stream()
                .filter(translation -> language.equals(translation.getId().getLanguageCode()))
                .map(translation -> translation.getName())
                .filter(StringUtils::hasText)
                .findFirst().orElse(product.getSku());
        try {
            email.sendProductAvailability(alert.getUser().getEmail(), product.getId(), name, product.acceptsPreorders(), language);
            alert.markSent(now);
        } catch (MailException ex) {
            alert.retryAfter(now.plusMinutes(30));
            log.warn("Product availability email for alert {} could not be sent ({})",
                    alertId, ex.getClass().getSimpleName());
        }
    }
}
