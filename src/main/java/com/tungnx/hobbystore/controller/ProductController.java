package com.tungnx.hobbystore.controller;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.service.ProductService;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Autowired
    private ProductService productService;

    // API: GET /api/products (Gộp chung Lấy danh sách & Lọc/Tìm kiếm)
    @GetMapping
    public ResponseEntity<?> getProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categorySlug,
            @RequestParam(required = false) String seriesSlug,
            @RequestParam(required = false) Long manufacturerId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "vi") String lang) {
        
        // Gọi thẳng hàm searchProducts trong Service và truyền đủ các tham số mới
        return ResponseEntity.ok(productService.searchProducts(
                keyword, categorySlug, seriesSlug, manufacturerId, minPrice, maxPrice, page, size, lang));
    }

    // API Lấy chi tiết: GET /api/products/{id}?lang=vi
    @GetMapping("/{id}")
    public ResponseEntity<?> getProductDetail(
            @PathVariable Long id, 
            @RequestParam(defaultValue = "vi") String lang) {
        
        try {
            return ResponseEntity.ok(productService.getProductById(id, lang));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
}