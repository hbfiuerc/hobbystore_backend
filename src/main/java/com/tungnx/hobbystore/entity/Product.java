package com.tungnx.hobbystore.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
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
    private ProductStatus status =ProductStatus.IN_STOCK; 

    @Column(name = "condition_rank")
    private String conditionRank;

    @Column(name = "release_date")
    private LocalDate releaseDate;

    @Column(name = "is_preorder")
    private Boolean isPreorder = false;

    // Ngày dự kiến hàng về
    @Column(name = "expected_release_date")
    private LocalDate expectedReleaseDate;

    public boolean acceptsPreorders() {
        return Boolean.TRUE.equals(isPreorder) || status == ProductStatus.PRE_ORDER;
    }

    public boolean availableToOrder() {
        return !Boolean.TRUE.equals(isDeleted) && stockQuantity != null && stockQuantity > 0
                && priceVnd != null && priceVnd.signum() >= 0
                && status != ProductStatus.OUT_OF_STOCK && status != ProductStatus.COMING_SOON;
    }

    // Số tiền cọc tối thiểu
    @Column(name = "deposit_amount")
    private BigDecimal depositAmount;
    
    @Column(name = "is_deleted", columnDefinition = "boolean default false")
    private Boolean isDeleted = false;

    // 1-N 
    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    @EqualsAndHashCode.Exclude 
    @ToString.Exclude         
    private List<ProductTranslation> translations = new ArrayList<>();

    
    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private List<ProductImage> images = new ArrayList<>(); 

    // 1 n
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manufacturer_id")
    private Manufacturer manufacturer;

    // 1 n
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "series_id")
    private Series series;

    // 1 n
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private List<Wishlist> wishlists = new ArrayList<>();
}
