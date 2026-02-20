package com.tungnx.hobbystore.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.tungnx.hobbystore.dto.ProductRequestDTO;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductImage;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.ProductTranslationKey;
import com.tungnx.hobbystore.enums.ProductStatus;
import com.tungnx.hobbystore.repository.ProductImageRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.ProductTranslationRepository;

@Service
public class AdminProductService {
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductTranslationRepository translationRepository; 
    @Autowired private ProductImageRepository imageRepository; 
    // ... Autowired Category, Manufacturer Repository ...

    @Transactional
    public Product createProduct(ProductRequestDTO request) {
        // 1. Lưu bảng Product gốc
        Product product = new Product();
        product.setSku(request.getSku());
        product.setPriceJpy(request.getPriceJpy());
        product.setPriceVnd(request.getPriceVnd());
        product.setStockQuantity(request.getStockQuantity());
        // Chuyển String ("IN_STOCK") thành Enum (ProductStatus.IN_STOCK)
        product.setStatus(ProductStatus.valueOf(request.getStatus()));
        // Set category, manufacturer dựa trên ID (bỏ qua đoạn findById để code ngắn gọn)
        
        Product savedProduct = productRepository.save(product);

        // 2. Lưu Translations
        if (request.getTranslations() != null) {
            for (ProductRequestDTO.TranslationRequest t : request.getTranslations()) {
                ProductTranslation pt = new ProductTranslation();
                // Set Composite Key
                ProductTranslationKey key = new ProductTranslationKey(savedProduct.getId(), t.getLanguageCode());
                pt.setId(key);
                pt.setProduct(savedProduct);
                pt.setName(t.getName());
                pt.setDescription(t.getDescription());
                translationRepository.save(pt);
            }
        }

        // 3. Lưu Images
        if (request.getImageUrls() != null) {
            for (String url : request.getImageUrls()) {
                ProductImage img = new ProductImage();
                img.setProduct(savedProduct);
                img.setImageUrl(url);
                img.setIsThumbnail(false); // Logic set thumbnail tùy bạn
                imageRepository.save(img);
            }
        }
        return savedProduct;
    }
    
    // Hàm Delete (FR26)
    public void deleteProduct(Long id) {
        productRepository.deleteById(id); // Cascade Type ALL sẽ tự xóa translation và image
    }

    // API Sửa sản phẩm: PUT /api/admin/products/{id}
    @PutMapping("/{id}")
    public ResponseEntity<?> updateProduct(@PathVariable Long id, @RequestBody ProductRequestDTO request) {
        // Logic gọi Service để update (Bạn hãy tự bổ sung logic này vào Service nhé)
        // adminProductService.updateProduct(id, request);
        return ResponseEntity.ok("Cập nhật thành công (Demo)"); 
    }
}