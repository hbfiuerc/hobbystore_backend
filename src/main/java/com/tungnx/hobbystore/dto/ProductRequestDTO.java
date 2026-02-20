package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.util.List;

import lombok.Data;

@Data
public class ProductRequestDTO {
    private String sku;
    private BigDecimal priceJpy;
    private BigDecimal priceVnd;
    private Integer stockQuantity;
    private String status;
    private Long categoryId;
    private Long manufacturerId;
    private Long seriesId;

    // Danh sách bản dịch (để tạo luôn tên Tiếng Việt/Nhật)
    private List<TranslationRequest> translations;
    
    // Danh sách link ảnh (sau khi đã upload lên Cloudinary)
    private List<String> imageUrls; 

    @Data
    public static class TranslationRequest {
        private String languageCode; // "vi", "ja"
        private String name;
        private String description;
    }
}