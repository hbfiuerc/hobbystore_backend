package com.tungnx.hobbystore.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "preorder_batches", uniqueConstraints = @UniqueConstraint(
        name = "uk_preorder_batch_product_code", columnNames = {"product_id", "code"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PreorderBatch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Column(nullable = false, length = 60)
    private String code;

    @Column(name = "expected_on", nullable = false)
    private LocalDate expectedOn;

    @Column(name = "arrived_on")
    private LocalDate arrivedOn;

    @Column(nullable = false)
    private int quantity;

    public PreorderBatch(Product product, String code, LocalDate expectedOn, LocalDate arrivedOn, int quantity) {
        this.product = product;
        update(code, expectedOn, arrivedOn, quantity);
    }

    public void update(String code, LocalDate expectedOn, LocalDate arrivedOn, int quantity) {
        this.code = code;
        this.expectedOn = expectedOn;
        this.arrivedOn = arrivedOn;
        this.quantity = quantity;
    }
}
