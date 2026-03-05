package com.tungnx.hobbystore.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    // THÊM HÀM NÀY VÀO TRONG AdminProductService.java
    @Transactional
    public Product updateProduct(Long id, ProductRequestDTO request) {
        // 1. Tìm sản phẩm cũ trong Database
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm có ID: " + id));

        // 2. Cập nhật thông tin cơ bản
        product.setSku(request.getSku());
        product.setPriceJpy(request.getPriceJpy());
        product.setPriceVnd(request.getPriceVnd());
        product.setStockQuantity(request.getStockQuantity());
        
        // Tự động tính trạng thái dựa trên số lượng kho (vì Frontend không gửi status)
        if (request.getStockQuantity() > 0) {
            product.setStatus(ProductStatus.IN_STOCK);
        } else {
            product.setStatus(ProductStatus.OUT_OF_STOCK);
        }

        Product savedProduct = productRepository.save(product);

        // 3. Cập nhật Đa ngôn ngữ (Translations)
        if (request.getTranslations() != null) {
            for (ProductRequestDTO.TranslationRequest t : request.getTranslations()) {
                ProductTranslationKey key = new ProductTranslationKey(savedProduct.getId(), t.getLanguageCode());
                
                // Tìm xem ngôn ngữ này đã có chưa, nếu chưa có thì tạo mới
                ProductTranslation pt = translationRepository.findById(key)
                        .orElse(new ProductTranslation());
                
                pt.setId(key);
                pt.setProduct(savedProduct);
                pt.setName(t.getName());
                pt.setDescription(t.getDescription());
                
                translationRepository.save(pt);
            }
        }

        // 4. Cập nhật Hình ảnh
        if (request.getImageUrls() != null && !request.getImageUrls().isEmpty()) {
            // Xóa các ảnh cũ (nếu có) để tránh bị rác dữ liệu
            if (product.getImages() != null && !product.getImages().isEmpty()) {
                imageRepository.deleteAll(product.getImages());
                product.getImages().clear();
            }
            
            // Lưu ảnh mới
            for (String url : request.getImageUrls()) {
                ProductImage img = new ProductImage();
                img.setProduct(savedProduct);
                img.setImageUrl(url);
                img.setIsThumbnail(true); // Đặt làm ảnh chính
                imageRepository.save(img);
            }
        }

        return savedProduct;
    }
    
}