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
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "product_availability_alerts",
        uniqueConstraints = @UniqueConstraint(name = "uk_product_alert_user_product", columnNames = {"user_id", "product_id"}),
        indexes = @Index(name = "idx_product_alert_delivery", columnList = "sent_at, next_attempt_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductAvailabilityAlert {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Column(nullable = false, length = 2)
    private String language;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "next_attempt_at", nullable = false)
    private LocalDateTime nextAttemptAt;

    public ProductAvailabilityAlert(User user, Product product, String language, LocalDateTime now) {
        this.user = user;
        this.product = product;
        renew(language, now);
    }

    public void renew(String language, LocalDateTime now) {
        this.language = language;
        this.nextAttemptAt = now;
        this.sentAt = null;
    }

    public void markSent(LocalDateTime now) {
        this.sentAt = now;
    }

    public void retryAfter(LocalDateTime time) {
        this.nextAttemptAt = time;
    }
}
