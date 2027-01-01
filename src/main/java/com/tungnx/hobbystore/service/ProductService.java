package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductImage;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.specification.ProductSpecification;

@Service
public class ProductService {
    @Autowired
    private ProductRepository productRepository;

    private Map<String, Object> convertToMap(Product product, String langCode) {
        Map<String, Object> map = new HashMap<>();

        map.put("id", product.getId());
        map.put("sku", product.getSku());
        map.put("price_vnd", product.getPriceVnd());
        map.put("price_jpy", product.getPriceJpy());
        map.put("stock_quantity", product.getStockQuantity());
        map.put("status", product.getStatus());
        map.put("availableToOrder", product.availableToOrder());
        map.put("releaseDate", product.getReleaseDate());
        map.put("condition_rank", product.getConditionRank());
        map.put("isPreorder", Boolean.TRUE.equals(product.getIsPreorder()));
        map.put("depositAmount", product.getDepositAmount());
        map.put("expectedReleaseDate", product.getExpectedReleaseDate());

        String thumbnail = null;
        if (product.getImages() != null && !product.getImages().isEmpty()) {
            thumbnail = product.getImages().stream()
                    .filter(image -> Boolean.TRUE.equals(image.getIsThumbnail()))
                    .map(ProductImage::getImageUrl)
                    .findFirst()
                    .orElse(product.getImages().get(0).getImageUrl());
        }
        map.put("thumbnail", thumbnail);

        List<String> imageUrls = new java.util.ArrayList<>();
        if (product.getImages() != null && !product.getImages().isEmpty()) {
            imageUrls = product.getImages().stream()
                    .map(ProductImage::getImageUrl)
                    .collect(Collectors.toList());
        }
        map.put("images", imageUrls);

        ProductTranslation selectedTranslation = null;
        if (product.getTranslations() != null) {
            selectedTranslation = product.getTranslations().stream()
                    .filter(t -> t.getId().getLanguageCode().equals(langCode))
                    .findFirst()
                    .orElse(null);

            if (selectedTranslation == null && !product.getTranslations().isEmpty()) {
                selectedTranslation = product.getTranslations().get(0);
            }
        }

        if (selectedTranslation != null) {
            map.put("name", selectedTranslation.getName());
            map.put("description", selectedTranslation.getDescription());
        } else {
            map.put("name", "[No Name]");
            map.put("description", "");
        }

        
        if (product.getManufacturer() != null) {
            Map<String, Object> mfgMap = new HashMap<>();
            mfgMap.put("id", product.getManufacturer().getId());
            mfgMap.put("name", product.getManufacturer().getName());
            map.put("manufacturer", mfgMap);
        }
        
        if (product.getSeries() != null) {
            Map<String, Object> seriesMap = new HashMap<>();
            seriesMap.put("id", product.getSeries().getId());
            seriesMap.put("slug", product.getSeries().getSlug());
            map.put("series", seriesMap);
        }

        if (product.getCategory() != null) {
            Map<String, Object> catMap = new HashMap<>();
            catMap.put("id", product.getCategory().getId());
            catMap.put("slug", product.getCategory().getSlug());
            map.put("category", catMap);
        }
        Map<String, Map<String, String>> translationsMap = new HashMap<>();
        if (product.getTranslations() != null) {
            for (ProductTranslation pt : product.getTranslations()) {
                Map<String, String> tData = new HashMap<>();
                tData.put("name", pt.getName());
                tData.put("description", pt.getDescription());
                translationsMap.put(pt.getId().getLanguageCode(), tData);
            }
        }
        map.put("translations", translationsMap);

        return map;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllProducts(String langCode) {
        List<Product> products = productRepository.findAll();
        return products.stream()
                .map(p -> convertToMap(p, langCode))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getWishlistProducts(Long userId, String langCode) {
        return productRepository.findProductsInWishlist(userId).stream()
                .filter(product -> !Boolean.TRUE.equals(product.getIsDeleted()))
                .map(product -> convertToMap(product, langCode))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<Map<String, Object>> searchProducts(
            String keyword, List<String> categorySlugs, List<String> seriesSlugs, List<Long> manufacturerIds, 
            BigDecimal minPrice, BigDecimal maxPrice, int page, int size, String langCode) {
        
        Specification<Product> spec = Specification.where(ProductSpecification.hasKeyword(keyword))
                .and((root, query, criteriaBuilder) -> 
                    criteriaBuilder.or(
                        criteriaBuilder.isNull(root.get("isDeleted")),
                        criteriaBuilder.isFalse(root.get("isDeleted"))
                    )
                )
                .and(ProductSpecification.hasPriceRange(minPrice, maxPrice))
                .and(ProductSpecification.hasCategorySlugs(categorySlugs)) 
                .and(ProductSpecification.hasSeriesSlugs(seriesSlugs))     
                .and(ProductSpecification.hasManufacturerIds(manufacturerIds));

        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Page<Product> productPage = productRepository.findAll(spec, pageable);

        return productPage.map(p -> convertToMap(p, langCode)); 
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getProductById(Long id, String langCode) {
        Product product = productRepository.findById(id)
                .filter(p -> p.getIsDeleted() == null || !p.getIsDeleted())
                .orElseThrow(() -> new NotFoundException("Sản phẩm không tồn tại"));
        
        
        return convertToMap(product, langCode);
    }
}
