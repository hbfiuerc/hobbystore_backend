package com.tungnx.hobbystore.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.service.ProductAvailabilityAlertService;

@RestController
@RequestMapping("/api/product-alerts")
public class ProductAvailabilityAlertController {
    private final ProductAvailabilityAlertService service;

    public ProductAvailabilityAlertController(ProductAvailabilityAlertService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    public AlertStatus status(@PathVariable Long id) {
        return new AlertStatus(service.subscribed(id));
    }

    @PutMapping("/{id}")
    public AlertStatus subscribe(@PathVariable Long id, @RequestParam(defaultValue = "vi") String lang) {
        service.subscribe(id, lang);
        return new AlertStatus(true);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> unsubscribe(@PathVariable Long id) {
        service.unsubscribe(id);
        return ResponseEntity.noContent().build();
    }

    public record AlertStatus(boolean subscribed) {
    }
}
