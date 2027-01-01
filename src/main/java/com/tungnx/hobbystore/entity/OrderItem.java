package com.tungnx.hobbystore.entity;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "order_id")
    @JsonIgnore
    private Order order;

    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product;

    private Integer quantity;

    @Column(name = "price_at_purchase")
    private BigDecimal priceAtPurchase; 

    @Column(name = "product_name_snapshot")
    private String productNameSnapshot; 

    @Column(name = "preorder_at_purchase")
    private Boolean preorderAtPurchase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preorder_batch_id")
    @JsonIgnore
    private PreorderBatch preorderBatch;

    public boolean tracksPreorder() {
        if (preorderAtPurchase != null) return preorderAtPurchase;
        // Legacy lines have no purchase snapshot. Use the VNPay order and the current product.
        return order != null && "VNPAY".equals(order.getPaymentMethod())
                && product != null && product.acceptsPreorders();
    }
}
