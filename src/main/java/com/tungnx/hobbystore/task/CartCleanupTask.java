package com.tungnx.hobbystore.task;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.entity.Cart;
import com.tungnx.hobbystore.repository.CartItemRepository;
import com.tungnx.hobbystore.repository.CartRepository;
import com.tungnx.hobbystore.service.EmailService;

@Component
public class CartCleanupTask {

    @Autowired 
    private CartRepository cartRepository;

    @Autowired 
    private CartItemRepository cartItemRepository;

    @Autowired 
    private EmailService emailService;

    @Scheduled(cron = "0 0 2 * * ?")
    // @Scheduled(cron = "*/10 * * * * *")
    @Transactional
    public void executeCartTasks() {
        System.out.println("--- [SHUMINATSU] Bắt đầu quét giỏ hàng bỏ quên ---");

        // LocalDateTime reminderThreshold = LocalDateTime.now().minusDays(2);
        LocalDateTime reminderThreshold = LocalDateTime.now().minusMinutes(1);
        List<Cart> abandonedCarts = cartRepository.findAbandonedCartsForEmail(reminderThreshold);

        if (!abandonedCarts.isEmpty()) {
            int successCount = 0;
            for (Cart cart : abandonedCarts) {

                if (cart.getUser() != null && cart.getUser().getEmail() != null) {
                    try {
                        emailService.sendCartReminder(
                            cart.getUser().getEmail(), 
                            cart.getUser().getFullName()
                        );
                        cart.setEmailSent(true); 
                        successCount++;
                    } catch (Exception e) {
                        System.err.println("Lỗi gửi mail cho Cart ID " + cart.getId() + ": " + e.getMessage());
                    }
                }
            }

            cartRepository.saveAll(abandonedCarts);
            System.out.println("LOG: Đã gửi email nhắc nhở thành công cho " + successCount + " khách hàng.");
        }
        LocalDateTime deleteThreshold = LocalDateTime.now().minusDays(30);
        // LocalDateTime deleteThreshold = LocalDateTime.now().minusMinutes(3);
        cartItemRepository.deleteItemsByCartUpdatedAt(deleteThreshold);
        int deletedCount = cartRepository.deleteOldCarts(deleteThreshold);
        
        System.out.println("LOG: Đã dọn dẹp " + deletedCount + " giỏ hàng quá hạn 30 ngày.");
        System.out.println("--- [SHUMINATSU] Kết thúc tiến trình ---");
    }
}