package com.tungnx.hobbystore.repository.specification;

import java.math.BigDecimal;
import java.util.List; // Import thêm cái này

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.CollectionUtils; // Dùng để check List rỗng
import org.springframework.util.StringUtils;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;

public class ProductSpecification {

    public static Specification<Product> hasKeyword(String keyword) {
        return (root, query, criteriaBuilder) -> {
            if (!StringUtils.hasText(keyword)) return null;

            Join<Product, ProductTranslation> translations = root.join("translations", JoinType.LEFT);
            String searchKeyword = "%" + keyword.toLowerCase() + "%";
            
            // Giúp không bị lặp sản phẩm khi join nhiều bản dịch
            query.distinct(true); 

            return criteriaBuilder.or(
                    criteriaBuilder.like(criteriaBuilder.lower(translations.get("name")), searchKeyword),
                    criteriaBuilder.like(criteriaBuilder.lower(root.get("sku")), searchKeyword)
            );
        };
    }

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

    public static Specification<Product> hasCategorySlugs(List<String> categorySlugs) {
        return (root, query, criteriaBuilder) -> {
            if (CollectionUtils.isEmpty(categorySlugs)) return null;
            return root.get("category").get("slug").in(categorySlugs);
        };
    }

    public static Specification<Product> hasSeriesSlugs(List<String> seriesSlugs) {
        return (root, query, criteriaBuilder) -> {
            if (CollectionUtils.isEmpty(seriesSlugs)) return null;
            return root.get("series").get("slug").in(seriesSlugs);
        };
    }

    public static Specification<Product> hasManufacturerIds(List<Long> manufacturerIds) {
        return (root, query, criteriaBuilder) -> {
            if (CollectionUtils.isEmpty(manufacturerIds)) return null;
            return root.get("manufacturer").get("id").in(manufacturerIds);
        };
    }
}