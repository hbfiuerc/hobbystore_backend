package com.tungnx.hobbystore.task;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.tungnx.hobbystore.entity.Cart;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.CartItemRepository;
import com.tungnx.hobbystore.repository.CartRepository;
import com.tungnx.hobbystore.service.EmailService;

@Component
public class CartCleanupTask {

    private static final Logger log = LoggerFactory.getLogger(CartCleanupTask.class);

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final EmailService emailService;

    public CartCleanupTask(CartRepository cartRepository, CartItemRepository cartItemRepository,
                           EmailService emailService) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.emailService = emailService;
    }

    @Scheduled(cron = "${app.cart-cleanup.cron:0 0 2 * * ?}")
    public void executeCartTasks() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime reminderThreshold = now.minusDays(2);
        LocalDateTime deleteThreshold = now.minusDays(30);

        int deletedItems = cartItemRepository.deleteItemsByCartUpdatedAt(deleteThreshold);
        int sentReminders = 0;

        for (Cart cart : cartRepository.findAbandonedCartsForEmail(reminderThreshold, deleteThreshold)) {
            User user = cart.getUser();
            if (!StringUtils.hasText(user.getEmail())) {
                continue;
            }

            try {
                emailService.sendCartReminder(user.getEmail(), user.getFullName());
            } catch (MailException ex) {
                log.warn("Không thể gửi email nhắc giỏ hàng ID {} ({})",
                        cart.getId(), ex.getClass().getSimpleName());
                continue;
            }

            cartRepository.markReminderSent(cart.getId(), cart.getUpdatedAt());
            sentReminders++;
        }

        log.info("Đã gửi {} email nhắc giỏ hàng và xóa {} dòng sản phẩm khỏi giỏ hàng quá hạn",
                sentReminders, deletedItems);
    }
}
