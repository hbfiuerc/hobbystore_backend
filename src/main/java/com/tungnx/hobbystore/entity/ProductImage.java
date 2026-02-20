package com.tungnx.hobbystore.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "product_images")
public class ProductImage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "image_url", nullable = false)
    private String imageUrl;

    @Column(name = "is_thumbnail")
    private Boolean isThumbnail = false; // Mặc định là false

    @Column(name = "display_order")
    private Integer displayOrder = 0;

    // Quan hệ ngược lại với Product
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id") // Tên cột khóa ngoại trong DB
    @JsonBackReference // Ngắt vòng lặp JSON khi serialize
    private Product product;
}