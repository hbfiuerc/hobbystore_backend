package com.tungnx.hobbystore.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payment_review_notes", indexes = @Index(
        name = "idx_payment_review_note_order", columnList = "order_id, id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentReviewNote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private Order order;

    @Column(name = "author_username", nullable = false, updatable = false)
    private String authorUsername;

    @Column(nullable = false, length = 1000, updatable = false)
    private String message;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public PaymentReviewNote(Order order, String authorUsername, String message, LocalDateTime createdAt) {
        this.order = order;
        this.authorUsername = authorUsername;
        this.message = message;
        this.createdAt = createdAt;
    }
}
