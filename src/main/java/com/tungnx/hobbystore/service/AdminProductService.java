package com.tungnx.hobbystore.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
            product = productRepository.findById(id).orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));
            
            product.getTranslations().size(); 
            product.getTranslations().clear(); 
            
            if (images != null && !images.isEmpty() && !images.get(0).isEmpty()) {
                product.getImages().size(); 
                product.getImages().clear();
            }
        } else {
            product = new Product();
            product.setTranslations(new ArrayList<>());
            product.setImages(new ArrayList<>());
        }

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
            product.setConditionRank(conditionRank); 
        }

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

    @Transactional
    public void deleteProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));
        
        product.setIsDeleted(true); 
        productRepository.save(product);
    }

    @Transactional
    public void restoreProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm để khôi phục"));
        
        product.setIsDeleted(false); 
        productRepository.save(product);
    }
    public List<Map<String, Object>> getAllProductsForAdmin(String langCode) {
        List<Product> products = productRepository.findAll(); 
        
        return products.stream()
                .map(p -> {
                    Map<String, Object> map = new HashMap<>();
                    
                    map.put("id", p.getId());
                    map.put("sku", p.getSku());
                    map.put("price_jpy", p.getPriceJpy());
                    map.put("price_vnd", p.getPriceVnd());
                    map.put("stock_quantity", p.getStockQuantity());
                    map.put("isDeleted", p.getIsDeleted() != null && p.getIsDeleted());
                    map.put("status", p.getStatus() != null ? p.getStatus().name() : "IN_STOCK");
                    map.put("condition_rank", p.getConditionRank());
                    map.put("release_date", p.getReleaseDate());

                    if (p.getCategory() != null) {
                        Map<String, Object> catMap = new HashMap<>();
                        catMap.put("id", p.getCategory().getId());
                        map.put("category", catMap);
                    }
                    if (p.getManufacturer() != null) {
                        Map<String, Object> mfgMap = new HashMap<>();
                        mfgMap.put("id", p.getManufacturer().getId());
                        map.put("manufacturer", mfgMap);
                    }
                    if (p.getSeries() != null) {
                        Map<String, Object> seriesMap = new HashMap<>();
                        seriesMap.put("id", p.getSeries().getId());
                        map.put("series", seriesMap);
                    }

                    Map<String, Object> transMap = new HashMap<>();
                    String defaultName = "[Chưa có tên]"; 
                    
                    if (p.getTranslations() != null && !p.getTranslations().isEmpty()) {
                        for (ProductTranslation pt : p.getTranslations()) {
                            Map<String, String> langData = new HashMap<>();
                            langData.put("name", pt.getName());
                            langData.put("description", pt.getDescription());
                            transMap.put(pt.getId().getLanguageCode(), langData); 
                            
                            if ("vi".equals(pt.getId().getLanguageCode())) {
                                defaultName = pt.getName();
                            }
                        }
                        if (defaultName.equals("[Chưa có tên]")) {
                            defaultName = p.getTranslations().get(0).getName();
                        }
                    }
                    map.put("translations", transMap);
                    map.put("name", defaultName); 
                    String thumbnail = null;
                    if (p.getImages() != null && !p.getImages().isEmpty()) {
                        thumbnail = p.getImages().stream()
                                .filter(img -> img.getIsThumbnail()) 
                                .map(img -> img.getImageUrl())        
                                .findFirst()                          
                                .orElse(p.getImages().get(0).getImageUrl());
                    }
                    map.put("thumbnail", thumbnail); 

                    return map;
                })
                .collect(Collectors.toList());
    }
    public Page<Product> getProductsForAdminWithPagination(int page, int size, String keyword, Long categoryId, Long manufacturerId) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        return productRepository.searchProductsAdmin(keyword, categoryId, manufacturerId, pageable);
}
}