package com.tungnx.hobbystore.entity;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@Embeddable
public class ProductTranslationKey implements Serializable {
    @Column(name = "product_id")
    private Long productId;

    @Column(name = "language_code")
    private String languageCode;

    
    public ProductTranslationKey(Long productId, String languageCode) {
        this.productId = productId;
        this.languageCode = languageCode;
    }
}