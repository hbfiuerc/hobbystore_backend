package com.tungnx.hobbystore.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.entity.Series;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.SeriesRepository;

@RestController
@RequestMapping("/api/admin/series")
public class AdminSeriesController {

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private ProductRepository productRepository;

    @GetMapping
    public ResponseEntity<?> getAllSeries() {
        return ResponseEntity.ok(seriesRepository.findAll());
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> createSeries(@RequestBody Series series) {
        return ResponseEntity.ok(seriesRepository.save(series));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> updateSeries(@PathVariable Long id, @RequestBody Series seriesDetails) {
        Series series = seriesRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy Series"));
        
        series.setSlug(seriesDetails.getSlug()); 
        
        return ResponseEntity.ok(seriesRepository.save(series));
    }

    // @DeleteMapping("/{id}")
    // @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    // public ResponseEntity<?> deleteSeries(@PathVariable Long id) {
    //     if(productRepository.existsBySeriesId(id)) {
    //         return ResponseEntity.badRequest().body("Không thể xóa Series vì vẫn còn sản phẩm thuộc Series này");
    //     }
    //     seriesRepository.deleteById(id);
    //     return ResponseEntity.ok("Đã xóa Series");
    // }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> hideSeries(@PathVariable Long id) {
        Series s = seriesRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy Series"));
        s.setEnabled(false); // Ẩn đi
        seriesRepository.save(s);
        return ResponseEntity.ok("Đã ẩn series");
    }

    @PutMapping("/{id}/restore")
    public ResponseEntity<?> restoreSeries(@PathVariable Long id) {
        Series s = seriesRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy Series"));
        s.setEnabled(true); // Hiện lại
        seriesRepository.save(s);
        return ResponseEntity.ok("Đã khôi phục series");
    }
}
