package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartItemResponse(Long id, Integer quantity, ProductResponse product) {
    public record ProductResponse(
            Long id,
            String sku,
            String name,
            BigDecimal priceVnd,
            Integer stockQuantity,
            String status,
            Boolean isPreorder,
            BigDecimal depositAmount,
            List<ImageResponse> images) {
    }

    public record ImageResponse(String imageUrl, Boolean isThumbnail, Integer displayOrder) {
    }
}
