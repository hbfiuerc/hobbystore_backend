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

    // API: GET /api/products?lang=vi (hoặc ja)
    @GetMapping
    public ResponseEntity<?> getProducts(@RequestParam(defaultValue = "vi") String lang) {
        return ResponseEntity.ok(productService.getAllProducts(lang));
    }

    @GetMapping("/search")
    public ResponseEntity<?> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "vi") String lang) {
        
        return ResponseEntity.ok(productService.searchProducts(keyword, minPrice, maxPrice, categoryId, page, size,lang));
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