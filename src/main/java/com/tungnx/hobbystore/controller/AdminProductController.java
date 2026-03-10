package com.tungnx.hobbystore.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    // Sửa lại thành @ModelAttribute để nhận cả text và file ảnh
    @PostMapping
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
            @RequestPart(value = "images", required = false) List<MultipartFile> images) { // Nhận mảng ảnh

        return ResponseEntity.ok(adminProductService.saveProductWithImages(
                id, sku, priceJpy, priceVnd, stockQuantity, 
                nameVi, descVi, nameJa, descJa, images));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteProduct(@PathVariable Long id) {
        adminProductService.deleteProduct(id);
        return ResponseEntity.ok("Đã xóa sản phẩm");
    }
}