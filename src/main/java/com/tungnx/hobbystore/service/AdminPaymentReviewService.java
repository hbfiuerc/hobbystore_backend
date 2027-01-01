package com.tungnx.hobbystore.service;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.dto.AdminPaymentReviewDTO;
import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.PaymentReviewNote;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.PaymentReviewNoteRepository;

@Service
public class AdminPaymentReviewService {
    private static final int WAITING_MINUTES = 10;

    private final OrderRepository orders;
    private final PaymentReviewNoteRepository notes;
    private final CurrentUserService currentUser;

    public AdminPaymentReviewService(OrderRepository orders, PaymentReviewNoteRepository notes,
            CurrentUserService currentUser) {
        this.orders = orders;
        this.notes = notes;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public Page<AdminPaymentReviewDTO> findOrders(String search, Pageable pageable) {
        String term = search.strip();
        boolean orderOnly = term.startsWith("#");
        if (orderOnly) term = term.substring(1).strip();
        String literal = term.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return orders.findPaymentsForReview(LocalDateTime.now().minusMinutes(WAITING_MINUTES),
                literal, parseOrderId(term), orderOnly, pageable);
    }

    @Transactional(readOnly = true)
    public Page<ReviewNote> listNotes(Long orderId, Pageable pageable) {
        requireVnpayOrder(orderId);
        return notes.findByOrderIdOrderByIdDesc(orderId, pageable).map(ReviewNote::from);
    }

    @Transactional
    public ReviewNote addNote(Long orderId, String message) {
        Order order = requireVnpayOrder(orderId);
        String username = currentUser.requireCurrentUser().getUsername();
        return ReviewNote.from(notes.save(new PaymentReviewNote(order, username, message.strip(), LocalDateTime.now())));
    }

    private Order requireVnpayOrder(Long orderId) {
        Order order = orders.findById(orderId).orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));
        if (!"VNPAY".equals(order.getPaymentMethod())) {
            throw new BadRequestException("Ghi chú đối soát chỉ áp dụng cho đơn VNPay");
        }
        return order;
    }

    private long parseOrderId(String term) {
        try {
            return Long.parseLong(term);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    public record ReviewNote(Long id, String authorUsername, String message, LocalDateTime createdAt) {
        static ReviewNote from(PaymentReviewNote note) {
            return new ReviewNote(note.getId(), note.getAuthorUsername(), note.getMessage(), note.getCreatedAt());
        }
    }
}
