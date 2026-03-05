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

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.specification.ProductSpecification;

@Service
public class ProductService {
    @Autowired
    private ProductRepository productRepository;

    private Map<String, Object> convertToMap(Product product, String langCode) {
        Map<String, Object> map = new HashMap<>();

        // 1. Map các trường cơ bản (Không phụ thuộc ngôn ngữ)
        map.put("id", product.getId());
        map.put("sku", product.getSku());
        map.put("price_vnd", product.getPriceVnd());
        map.put("price_jpy", product.getPriceJpy());
        map.put("stock_quantity", product.getStockQuantity());
        map.put("status", product.getStatus());

        // 2. Xử lý hình ảnh (Lấy ảnh thumbnail hoặc ảnh đầu tiên)
        String thumbnail = null;
        if (product.getImages() != null && !product.getImages().isEmpty()) {
            // Tìm ảnh được đánh dấu là thumbnail, nếu không có thì lấy ảnh đầu tiên
            thumbnail = product.getImages().stream()
                    .filter(img -> img.getIsThumbnail())
                    .map(img -> img.getImageUrl())
                    .findFirst()
                    .orElse(product.getImages().get(0).getImageUrl());
        }
        map.put("thumbnail", thumbnail);

        // 3. Xử lý Đa ngôn ngữ (Phần quan trọng nhất)
        ProductTranslation selectedTranslation = null;

        if (product.getTranslations() != null) {
            // Bước 3a: Cố gắng tìm bản dịch đúng với langCode (ví dụ: 'vi')
            selectedTranslation = product.getTranslations().stream()
                    .filter(t -> t.getId().getLanguageCode().equals(langCode))
                    .findFirst()
                    .orElse(null);

            // Bước 3b: FALLBACK (Cơ chế dự phòng)
            // Nếu không tìm thấy tiếng Việt (ví dụ chưa dịch), thì lấy tiếng Anh hoặc cái đầu tiên tìm thấy.
            // Tránh trường hợp trả về null làm web bị lỗi hoặc trắng trơn.
            if (selectedTranslation == null && !product.getTranslations().isEmpty()) {
                selectedTranslation = product.getTranslations().get(0);
            }
        }

        // 4. Put dữ liệu ngôn ngữ vào Map
        if (selectedTranslation != null) {
            map.put("name", selectedTranslation.getName());
            map.put("description", selectedTranslation.getDescription()); // Có thể cắt ngắn nếu chỉ hiện danh sách
        } else {
            // Trường hợp xấu nhất: Sản phẩm không có bất kỳ bản dịch nào
            map.put("name", "[No Name]");
            map.put("description", "");
        }

        return map;
    }

    // public List<Map<String, Object>> getAllProducts(String langCode) {
    //     List<Product> products = productRepository.findAll();

    //     // Convert Product Entity thành JSON object đơn giản chỉ chứa ngôn ngữ cần thiết
    //     return products.stream().map(p -> {
    //         // 1. Tìm bản dịch phù hợp
    //         ProductTranslation translation = p.getTranslations().stream()
    //                 .filter(t -> t.getId().getLanguageCode().equals(langCode))
    //                 .findFirst()
    //                 .orElse(p.getTranslations().isEmpty() ? null : p.getTranslations().iterator().next());

    //         // 2. Tạo Map (Dùng HashMap để tránh lỗi nếu có giá trị null)
    //         Map<String, Object> map = new HashMap<>();
    //         map.put("id", p.getId());
    //         map.put("sku", p.getSku());
    //         map.put("price_vnd", p.getPriceVnd());
    //         map.put("name", translation != null ? translation.getName() : "No Name");
    //         map.put("description", translation != null ? translation.getDescription() : "");
            
    //         return map;
    //     }).collect(Collectors.toList());
    // }
    public List<Map<String, Object>> getAllProducts(String langCode) {
        // 1. Lấy tất cả sản phẩm từ DB
        List<Product> products = productRepository.findAll();

        // 2. Dùng Stream API để convert từng Product thành Map xịn xò (có đủ Thumbnail)
        return products.stream()
                .map(p -> convertToMap(p, langCode)) // <--- GỌI LẠI HÀM CONVERT TẠI ĐÂY
                .collect(Collectors.toList());
    }

    //hàm tìm kiếm kết hợp
    public Page<Map<String, Object>> searchProducts(String keyword, BigDecimal minPrice, BigDecimal maxPrice, Long categoryId, int page, int size, String langCode) {
        Specification<Product> spec = Specification.where(ProductSpecification.hasKeyword(keyword))
                .and(ProductSpecification.hasPriceRange(minPrice, maxPrice))
                .and(ProductSpecification.hasCategoryId(categoryId));

        Pageable pageable = PageRequest.of(page, size);
        Page<Product> productPage = productRepository.findAll(spec, pageable);

        // Convert sang DTO/Map như bài trước để trả về đúng ngôn ngữ (Bỏ qua đoạn convert để code ngắn gọn)
        return productPage.map(p -> convertToMap(p,langCode)); 
    }

    // Lấy chi tiết 1 sản phẩm
    public Map<String, Object> getProductById(Long id, String langCode) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Sản phẩm không tồn tại!"));
        
        // Tái sử dụng hàm convertToMap xịn xò đã viết ở bài trước
        return convertToMap(product, langCode);
    }
}