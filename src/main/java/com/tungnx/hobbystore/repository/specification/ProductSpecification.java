package com.tungnx.hobbystore.repository.specification;

import java.math.BigDecimal;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;

public class ProductSpecification {

    // 1. Lọc theo từ khóa (Tìm trong tên Đa ngôn ngữ HOẶC mã SKU)
    public static Specification<Product> hasKeyword(String keyword) {
        return (root, query, criteriaBuilder) -> {
            if (!StringUtils.hasText(keyword)) return null;

            // Dùng LEFT JOIN để không bỏ sót sản phẩm chưa có bản dịch
            Join<Product, ProductTranslation> translations = root.join("translations", JoinType.LEFT);
            
            String searchKeyword = "%" + keyword.toLowerCase() + "%";
            
            // SQL: WHERE lower(translation.name) LIKE %keyword% OR lower(product.sku) LIKE %keyword%
            return criteriaBuilder.or(
                    criteriaBuilder.like(criteriaBuilder.lower(translations.get("name")), searchKeyword),
                    criteriaBuilder.like(criteriaBuilder.lower(root.get("sku")), searchKeyword)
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

    // 3. Lọc theo Danh mục (Dùng Slug thay vì ID)
    public static Specification<Product> hasCategorySlug(String categorySlug) {
        return (root, query, criteriaBuilder) -> {
            if (!StringUtils.hasText(categorySlug)) return null;
            return criteriaBuilder.equal(root.get("category").get("slug"), categorySlug);
        };
    }

    // 4. Lọc theo Series (Tác phẩm)
    public static Specification<Product> hasSeriesSlug(String seriesSlug) {
        return (root, query, criteriaBuilder) -> {
            if (!StringUtils.hasText(seriesSlug)) return null;
            return criteriaBuilder.equal(root.get("series").get("slug"), seriesSlug);
        };
    }

    // 5. Lọc theo Hãng sản xuất (Dùng ID)
    public static Specification<Product> hasManufacturerId(Long manufacturerId) {
        return (root, query, criteriaBuilder) -> {
            if (manufacturerId == null) return null;
            return criteriaBuilder.equal(root.get("manufacturer").get("id"), manufacturerId);
        };
    }
}