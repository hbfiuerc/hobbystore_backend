package com.tungnx.hobbystore.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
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

    
    @ManyToOne
    @MapsId("productId") 
    @JoinColumn(name = "product_id")
    @JsonBackReference 
    private Product product;
}