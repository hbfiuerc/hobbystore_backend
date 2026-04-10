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

    @GetMapping("/menu")
    public ResponseEntity<?> getMenuData() {
        Map<String, Object> menuData = new HashMap<>();
        
        menuData.put("categories", categoryRepository.findAll().stream()
        .filter(c -> c.getEnabled() == null || c.getEnabled()).toList());

        menuData.put("manufacturers", manufacturerRepository.findAll().stream()
        .filter(m -> m.getEnabled() == null || m.getEnabled()).toList());

        menuData.put("series", seriesRepository.findAll().stream()
        .filter(s -> s.getEnabled() == null || s.getEnabled()).toList());
        
        return ResponseEntity.ok(menuData);
    }
}