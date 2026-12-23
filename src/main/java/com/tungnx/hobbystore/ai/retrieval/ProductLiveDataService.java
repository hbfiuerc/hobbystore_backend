package com.tungnx.hobbystore.ai.retrieval;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.repository.ProductRepository;

@Service
public class ProductLiveDataService {

    private final ProductRepository productRepository;

    public ProductLiveDataService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public Map<Long, LiveProductData> findByIds(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return productRepository.findAllById(ids).stream()
                .filter(product -> !Boolean.TRUE.equals(product.getIsDeleted()))
                .map(this::toLiveData)
                .collect(Collectors.toMap(
                        LiveProductData::id,
                        Function.identity(),
                        (first, ignored) -> first,
                        LinkedHashMap::new));
    }

    @Transactional(readOnly = true)
    public List<LiveProductData> findExactReference(String reference) {
        if (reference == null || reference.isBlank()) return List.of();
        return productRepository.findExactActiveBySkuOrTranslationName(reference.trim()).stream()
                .filter(product -> !Boolean.TRUE.equals(product.getIsDeleted()))
                .map(this::toLiveData)
                .toList();
    }

    private LiveProductData toLiveData(Product product) {
        return new LiveProductData(
                product.getId(),
                product.getSku(),
                productName(product),
                product.getPriceVnd(),
                product.getStockQuantity(),
                product.getStatus() == null ? "UNKNOWN" : product.getStatus().name(),
                Boolean.TRUE.equals(product.getIsPreorder()),
                product.getCategory() == null ? null : product.getCategory().getSlug(),
                product.getManufacturer() == null ? null : product.getManufacturer().getName(),
                product.getSeries() == null ? null : product.getSeries().getSlug());
    }

    private String productName(Product product) {
        return product.getTranslations().stream()
                .filter(translation -> "vi".equalsIgnoreCase(translation.getId().getLanguageCode()))
                .map(ProductTranslation::getName)
                .findFirst()
                .orElseGet(() -> product.getTranslations().stream()
                        .map(ProductTranslation::getName)
                        .findFirst()
                        .orElse(product.getSku()));
    }

    public record LiveProductData(
            Long id,
            String sku,
            String name,
            BigDecimal priceVnd,
            Integer stockQuantity,
            String status,
            boolean preorder,
            String category,
            String manufacturer,
            String series) {

        public String asContext() {
            NumberFormat currency = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
            return "Tên: " + name + "\n" +
                    "SKU: " + sku + "\n" +
                    "Giá hiện tại: " + (priceVnd == null ? "chưa cập nhật" : currency.format(priceVnd) + " VND") + "\n" +
                    "Tồn kho hiện tại: " + (stockQuantity == null ? "chưa cập nhật" : stockQuantity) + "\n" +
                    "Trạng thái: " + status + "\n" +
                    "Đặt trước: " + (preorder ? "có" : "không") + "\n" +
                    "Danh mục: " + value(category) + "\n" +
                    "Hãng: " + value(manufacturer) + "\n" +
                    "Series: " + value(series);
        }

        private String value(String value) {
            return value == null || value.isBlank() ? "chưa cập nhật" : value;
        }
    }
}
