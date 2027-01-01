package com.tungnx.hobbystore.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.tungnx.hobbystore.entity.Cart;
import com.tungnx.hobbystore.entity.CartItem;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.service.EmailDelivery;
import com.tungnx.hobbystore.service.EmailService;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.persistence.EntityManager;

@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@Import({CartCleanupTask.class, EmailService.class, EmailDelivery.class})
class CartCleanupTaskTest {

    @Autowired private CartCleanupTask task;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private JavaMailSender mailSender;

    @Test
    void removesExpiredItemsAndRetriesFailedRemindersWithoutResettingCartAge() {
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        LocalDateTime lastActivity = now.minusDays(3);
        Long expiredCart = createCart("expired", now.minusDays(31), 2);
        Long recentCart = createCart("recent", now.minusDays(1), 1);
        Long abandonedCart = createCart("abandoned", lastActivity, 1);
        Long emptyCart = createCart("empty", lastActivity, 0);
        entityManager.clear();

        List<String> recipients = new ArrayList<>();
        when(mailSender.createMimeMessage()).thenAnswer(call -> new MimeMessage((Session) null));
        doAnswer(call -> {
            MimeMessage message = call.getArgument(0);
            recipients.add(message.getAllRecipients()[0].toString());
            if (recipients.size() == 1) {
                throw new MailSendException("SMTP unavailable");
            }
            return null;
        }).when(mailSender).send(any(MimeMessage.class));

        task.executeCartTasks();

        assertThat(countItems(expiredCart)).isZero();
        assertThat(entityManager.find(Cart.class, expiredCart)).isNotNull();
        assertThat(countItems(recentCart)).isEqualTo(1);
        assertThat(countItems(abandonedCart)).isEqualTo(1);
        assertThat(countItems(emptyCart)).isZero();
        assertThat(recipients).containsExactly("abandoned@example.test");
        assertThat(entityManager.find(Cart.class, abandonedCart).isEmailSent()).isFalse();
        entityManager.clear();

        task.executeCartTasks();
        entityManager.clear();

        Cart remindedCart = entityManager.find(Cart.class, abandonedCart);
        assertThat(remindedCart.isEmailSent()).isTrue();
        assertThat(remindedCart.getUpdatedAt()).isEqualTo(lastActivity);
        entityManager.clear();

        task.executeCartTasks();

        assertThat(recipients).containsExactly("abandoned@example.test", "abandoned@example.test");
    }

    private Long createCart(String username, LocalDateTime lastActivity, int itemCount) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.test");
        user.setFullName(username);
        entityManager.persist(user);

        Cart cart = new Cart();
        cart.setUser(user);
        entityManager.persist(cart);

        for (int index = 0; index < itemCount; index++) {
            Product product = new Product();
            product.setSku(username + "-" + index);
            entityManager.persist(product);

            CartItem item = new CartItem();
            item.setCart(cart);
            item.setProduct(product);
            item.setQuantity(1);
            entityManager.persist(item);
        }

        jdbc.update("UPDATE carts SET updated_at = ? WHERE id = ?", lastActivity, cart.getId());
        return cart.getId();
    }

    private int countItems(Long cartId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM cart_items WHERE cart_id = ?", Integer.class, cartId);
    }
}
