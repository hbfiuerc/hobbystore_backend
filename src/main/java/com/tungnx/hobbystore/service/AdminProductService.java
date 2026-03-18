package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductImage;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.ProductTranslationKey;
import com.tungnx.hobbystore.enums.ProductStatus;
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
            Long seriesId, Long categoryId, String status, String conditionRank,LocalDate releaseDate,List<MultipartFile> images) {

        Product product;
        if (id != null) {
            // SỬA SẢN PHẨM CŨ
            product = productRepository.findById(id).orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));
            
            product.getTranslations().size(); 
            product.getTranslations().clear(); 
            
            // Xóa mảng ảnh cũ 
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

        // Cập nhật thông tin 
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

        if (product.getId() == null) {
            product = productRepository.save(product);
        }

        if (status != null && !status.isEmpty()) {
            product.setStatus(ProductStatus.valueOf(status)); 
        } else if (id == null) {
            product.setStatus(ProductStatus.IN_STOCK); 
        }

        if (releaseDate != null) {
            product.setReleaseDate(releaseDate);
        }

        
        if (conditionRank != null && !conditionRank.isEmpty()) {
            product.setCondition_rank(conditionRank); 
        }

        // Thêm bản dịch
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

        // Upload ảnh lên Cloudinary
        if (images != null && !images.isEmpty() && !images.get(0).isEmpty()) {
            for (int i = 0; i < images.size(); i++) {
                MultipartFile file = images.get(i);
                if (!file.isEmpty()) {
                    String imageUrl = cloudinaryService.uploadFile(file); 
                    
                    ProductImage pImage = new ProductImage();
                    pImage.setImageUrl(imageUrl);
                    pImage.setProduct(product);
                    pImage.setDisplayOrder(i);
                    pImage.setIsThumbnail(i == 0); 
                    
                    product.getImages().add(pImage);
                }
            }
        }

        
        return productRepository.save(product);
    }

    public void deleteProduct(Long id) {
        productRepository.deleteById(id);
    }
}