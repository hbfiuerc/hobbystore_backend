package com.tungnx.hobbystore.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.tungnx.hobbystore.service.AdminProductService;

@RestController
@RequestMapping("/api/admin/products")
public class AdminProductController {
    
    @Autowired 
    private AdminProductService adminProductService;

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> createOrUpdateProduct(
            @RequestParam(required = false) Long id,
            @RequestParam String sku,
            @RequestParam BigDecimal priceJpy,
            @RequestParam BigDecimal priceVnd,
            @RequestParam Integer stockQuantity,
            @RequestParam String nameVi,
            @RequestParam String descVi,
            @RequestParam(required = false) String nameJa,
            @RequestParam(required = false) String descJa,
            @RequestParam(required = false) Long manufacturerId,
            @RequestParam(required = false) Long seriesId,
            @RequestParam(required = false) Long categoryId,
            
            
            @RequestParam(required = false) String status, 
            @RequestParam(required = false) String conditionRank,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate releaseDate,
            @RequestParam(required = false) Boolean isPreorder,
            @RequestParam(required = false) BigDecimal depositAmount,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expectedReleaseDate,
            
            @RequestPart(value = "images", required = false) List<MultipartFile> images) { 

        
        var savedProduct = adminProductService.saveProductWithImages(
                id, sku, priceJpy, priceVnd, stockQuantity, 
                nameVi, descVi, nameJa, descJa, manufacturerId, 
                seriesId, categoryId, status, conditionRank, releaseDate,
                isPreorder, depositAmount, expectedReleaseDate, images);
        return ResponseEntity.ok(Map.of("id", savedProduct.getId(), "message", "Lưu sản phẩm thành công"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> deleteProduct(@PathVariable Long id) {
        adminProductService.deleteProduct(id);
        return ResponseEntity.ok("Đã xóa sản phẩm");
    }

    @PutMapping("/{id}/restore")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> restoreProduct(@PathVariable Long id) {
        adminProductService.restoreProduct(id);
        return ResponseEntity.ok("Đã khôi phục sản phẩm thành công!");
    }

    @GetMapping("/all")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> getAllProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long manufacturerId
    ) {
        return ResponseEntity.ok(adminProductService.getProductsForAdminWithPagination(page, size, keyword, categoryId, manufacturerId));
    }
}
