package com.tungnx.hobbystore.entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import com.tungnx.hobbystore.enums.ProductStatus;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Data
@Entity
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String sku;

    @Column(name = "price_jpy")
    private BigDecimal priceJpy;

    @Column(name = "price_vnd")
    private BigDecimal priceVnd;

    private Integer stockQuantity;

    @Enumerated(EnumType.STRING)
    private ProductStatus status; // PRE_ORDER, IN_STOCK...

    // Quan hệ 1-N với bảng Translation
    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    @EqualsAndHashCode.Exclude // Nên thêm dòng này để tránh lỗi khi Lombok tạo mã hash
    @ToString.Exclude          // Nên thêm dòng này để tránh lỗi đệ quy vô hạn khi in log
    private List<ProductTranslation> translations = new ArrayList<>();

    // --- BỔ SUNG THÊM: Quan hệ với Image ---
    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private List<ProductImage> images = new ArrayList<>(); // Khởi tạo list rỗng để tránh NullPointerException

    // Mối quan hệ 1 sản phẩm thuộc 1 Hãng
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manufacturer_id")
    private Manufacturer manufacturer;

    // Mối quan hệ 1 sản phẩm thuộc 1 Series
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "series_id")
    private Series series;

    // Mối quan hệ 1 sản phẩm thuộc 1 Danh mục
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;
}
