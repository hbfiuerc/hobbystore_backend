package com.tungnx.hobbystore.ai.ingestion;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.ai.model.KnowledgeChunk;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.repository.ProductRepository;

@Component
public class ProductKnowledgeProvider implements KnowledgeProvider {

    private final ProductRepository productRepository;
    private final TextChunker textChunker;
    private final ContentHasher contentHasher;

    public ProductKnowledgeProvider(
            ProductRepository productRepository,
            TextChunker textChunker,
            ContentHasher contentHasher) {
        this.productRepository = productRepository;
        this.textChunker = textChunker;
        this.contentHasher = contentHasher;
    }

    @Override
    @Transactional(readOnly = true)
    public List<KnowledgeChunk> loadChunks() {
        List<KnowledgeChunk> result = new ArrayList<>();
        for (Product product : productRepository.findAllForAI()) {
            if (Boolean.TRUE.equals(product.getIsDeleted())) continue;
            for (ProductTranslation translation : product.getTranslations()) {
                result.addAll(toChunks(product, translation));
            }
        }
        return result;
    }

    private List<KnowledgeChunk> toChunks(Product product, ProductTranslation translation) {
        String language = translation.getId().getLanguageCode();
        String description = stripHtml(translation.getDescription());
        String header = buildHeader(product, translation.getName(), language);
        List<String> parts = textChunker.chunk(header + "\nMô tả: " + description);
        List<KnowledgeChunk> chunks = new ArrayList<>();
        for (int index = 0; index < parts.size(); index++) {
            String content = parts.get(index);
            String stableKey = "product:" + product.getId() + ":" + language + ":" + index;
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("document_type", "product");
            metadata.put("sku", product.getSku());
            metadata.put("category", product.getCategory() == null ? "" : product.getCategory().getSlug());
            metadata.put("manufacturer", product.getManufacturer() == null ? "" : product.getManufacturer().getName());
            metadata.put("series", product.getSeries() == null ? "" : product.getSeries().getSlug());
            metadata.put("preorder", Boolean.TRUE.equals(product.getIsPreorder()));
            chunks.add(new KnowledgeChunk(
                    UUID.nameUUIDFromBytes(stableKey.getBytes(StandardCharsets.UTF_8)).toString(),
                    "product:" + product.getId(),
                    product.getId(),
                    translation.getName(),
                    language,
                    content,
                    contentHasher.sha256(content),
                    metadata));
        }
        return chunks;
    }

    private String buildHeader(Product product, String name, String language) {
        return "Loại tài liệu: sản phẩm\n" +
                "Ngôn ngữ: " + language + "\n" +
                "Tên: " + name + "\n" +
                "SKU: " + product.getSku() + "\n" +
                "Danh mục: " + value(product.getCategory() == null ? null : product.getCategory().getSlug()) + "\n" +
                "Hãng: " + value(product.getManufacturer() == null ? null : product.getManufacturer().getName()) + "\n" +
                "Series: " + value(product.getSeries() == null ? null : product.getSeries().getSlug()) + "\n" +
                "Loại bán: " + (Boolean.TRUE.equals(product.getIsPreorder()) ? "đặt trước" : "bán thông thường");
    }

    private String stripHtml(String value) {
        if (value == null || value.isBlank()) return "Chưa có mô tả chi tiết.";
        return value.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
    }

    private String value(String value) {
        return value == null || value.isBlank() ? "chưa cập nhật" : value;
    }
}
