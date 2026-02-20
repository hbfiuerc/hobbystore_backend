package com.tungnx.hobbystore.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "product_translations")
public class ProductTranslation {

    @EmbeddedId
    private ProductTranslationKey id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "pre_order_terms", columnDefinition = "TEXT")
    private String preOrderTerms;

    // Quan hệ ngược lại với Product
    @ManyToOne
    @MapsId("productId") // Map phần productId trong Key với cột product_id
    @JoinColumn(name = "product_id")
    @JsonBackReference // Tránh lỗi vòng lặp vô hạn khi chuyển sang JSON
    private Product product;
}