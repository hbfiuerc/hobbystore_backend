package com.tungnx.hobbystore.repository.specification;

import java.math.BigDecimal;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;

public class ProductSpecification {

    // 1. Lọc theo từ khóa (Tìm trong bảng ProductTranslation)
    public static Specification<Product> hasKeyword(String keyword) {
        return (root, query, criteriaBuilder) -> {
            if (!StringUtils.hasText(keyword)) return null;

            // Join bảng Translation để tìm tên sản phẩm
            Join<Product, ProductTranslation> translations = root.join("translations", JoinType.INNER);
            
            // SQL: WHERE lower(translation.name) LIKE %keyword%
            return criteriaBuilder.like(
                    criteriaBuilder.lower(translations.get("name")), 
                    "%" + keyword.toLowerCase() + "%"
            );
        };
    }

    // 2. Lọc theo khoảng giá
    public static Specification<Product> hasPriceRange(BigDecimal minPrice, BigDecimal maxPrice) {
        return (root, query, criteriaBuilder) -> {
            if (minPrice == null && maxPrice == null) return null;

            if (minPrice != null && maxPrice != null) {
                return criteriaBuilder.between(root.get("priceVnd"), minPrice, maxPrice);
            } else if (minPrice != null) {
                return criteriaBuilder.greaterThanOrEqualTo(root.get("priceVnd"), minPrice);
            } else {
                return criteriaBuilder.lessThanOrEqualTo(root.get("priceVnd"), maxPrice);
            }
        };
    }

    // 3. Lọc theo Category ID
    public static Specification<Product> hasCategoryId(Long categoryId) {
        return (root, query, criteriaBuilder) -> {
            if (categoryId == null) return null;
            return criteriaBuilder.equal(root.get("category").get("id"), categoryId);
        };
    }
}