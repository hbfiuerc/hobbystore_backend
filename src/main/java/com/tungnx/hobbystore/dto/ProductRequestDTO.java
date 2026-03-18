package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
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
    private LocalDate releaseDate;

    // Danh sách bản dịch 
    private List<TranslationRequest> translations;
    
    
    private List<String> imageUrls; 

    @Data
    public static class TranslationRequest {
        private String languageCode; 
        private String name;
        private String description;
    }
}