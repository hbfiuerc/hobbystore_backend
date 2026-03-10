package com.tungnx.hobbystore.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.repository.CategoryRepository;
import com.tungnx.hobbystore.repository.ManufacturerRepository;
import com.tungnx.hobbystore.repository.SeriesRepository;

@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ManufacturerRepository manufacturerRepository;

    @Autowired
    private SeriesRepository seriesRepository;

    // API: GET /api/catalog/menu
    // Chức năng: Trả về toàn bộ Danh mục, Hãng và Series cùng lúc
    @GetMapping("/menu")
    public ResponseEntity<?> getMenuData() {
        Map<String, Object> menuData = new HashMap<>();
        
        // Lấy tất cả dữ liệu từ 3 bảng
        menuData.put("categories", categoryRepository.findAll());
        menuData.put("manufacturers", manufacturerRepository.findAll());
        menuData.put("series", seriesRepository.findAll());
        
        return ResponseEntity.ok(menuData);
    }
}