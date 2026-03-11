package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductImage;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.ProductTranslationKey;
import com.tungnx.hobbystore.repository.CategoryRepository;
import com.tungnx.hobbystore.repository.ManufacturerRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.SeriesRepository;

import jakarta.transaction.Transactional;

@Service
public class AdminProductService {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CloudinaryService cloudinaryService;

    @Autowired 
    private ManufacturerRepository manufacturerRepository;

    @Autowired 
    private SeriesRepository seriesRepository;

    @Autowired 
    private CategoryRepository categoryRepository;

    @Transactional
    public Product saveProductWithImages(
            Long id, String sku, BigDecimal priceJpy, BigDecimal priceVnd, Integer stockQuantity,
            String nameVi, String descVi, String nameJa, String descJa, Long manufacturerId, 
            Long seriesId, Long categoryId, List<MultipartFile> images) {

        Product product;
        if (id != null) {
            // SỬA SẢN PHẨM CŨ
            product = productRepository.findById(id).orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));
            
            // 🌟 BÍ QUYẾT CHỐNG LỖI: Gọi .size() để "đánh thức" Hibernate, sau đó mới .clear()
            product.getTranslations().size(); 
            product.getTranslations().clear(); 
            
            // Xóa mảng ảnh cũ (Chỉ xóa khi người dùng thực sự có chọn ảnh mới để tải lên)
            if (images != null && !images.isEmpty() && !images.get(0).isEmpty()) {
                product.getImages().size(); 
                product.getImages().clear();
            }
        } else {
            // THÊM SẢN PHẨM MỚI
            product = new Product();
            product.setTranslations(new ArrayList<>());
            product.setImages(new ArrayList<>());
        }

        // 1. Cập nhật thông tin cơ bản
        product.setSku(sku);
        product.setPriceJpy(priceJpy);
        product.setPriceVnd(priceVnd);
        product.setStockQuantity(stockQuantity);

        if (manufacturerId != null) {
            product.setManufacturer(manufacturerRepository.findById(manufacturerId).orElse(null));
        }
        if (seriesId != null) {
            product.setSeries(seriesRepository.findById(seriesId).orElse(null));
        }
        if (categoryId != null) {
            product.setCategory(categoryRepository.findById(categoryId).orElse(null));
        }

        // Đảm bảo sinh ra ID trước khi chèn bảng phụ
        if (product.getId() == null) {
            product = productRepository.save(product);
        }

        // 2. Thêm bản dịch
        ProductTranslation viTranslation = new ProductTranslation();
        viTranslation.setId(new ProductTranslationKey(product.getId(), "vi"));
        viTranslation.setProduct(product);
        viTranslation.setName(nameVi);
        viTranslation.setDescription(descVi);
        product.getTranslations().add(viTranslation);

        if (nameJa != null && !nameJa.isEmpty()) {
            ProductTranslation jaTranslation = new ProductTranslation();
            jaTranslation.setId(new ProductTranslationKey(product.getId(), "ja"));
            jaTranslation.setProduct(product);
            jaTranslation.setName(nameJa);
            jaTranslation.setDescription(descJa);
            product.getTranslations().add(jaTranslation);
        }

        // 3. Upload ảnh lên Cloudinary
        if (images != null && !images.isEmpty() && !images.get(0).isEmpty()) {
            for (int i = 0; i < images.size(); i++) {
                MultipartFile file = images.get(i);
                if (!file.isEmpty()) {
                    String imageUrl = cloudinaryService.uploadFile(file); 
                    
                    ProductImage pImage = new ProductImage();
                    pImage.setImageUrl(imageUrl);
                    pImage.setProduct(product);
                    pImage.setDisplayOrder(i);
                    pImage.setIsThumbnail(i == 0); // Ảnh đầu tiên làm ảnh bìa
                    
                    product.getImages().add(pImage);
                }
            }
        }

        // 4. Chốt hạ toàn bộ xuống Database
        return productRepository.save(product);
    }

    public void deleteProduct(Long id) {
        productRepository.deleteById(id);
    }
}