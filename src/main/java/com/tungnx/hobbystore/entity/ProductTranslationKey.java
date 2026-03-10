package com.tungnx.hobbystore.entity;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;
import lombok.NoArgsConstructor;
// ĐÃ XÓA @AllArgsConstructor Ở ĐÂY

@Data
@NoArgsConstructor
@Embeddable
public class ProductTranslationKey implements Serializable {
    @Column(name = "product_id")
    private Long productId;

    @Column(name = "language_code")
    private String languageCode;

    // Code viết tay này sẽ thay thế cho @AllArgsConstructor, đảm bảo VS Code hết báo đỏ!
    public ProductTranslationKey(Long productId, String languageCode) {
        this.productId = productId;
        this.languageCode = languageCode;
    }
}