package com.tungnx.hobbystore.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.repository.ManufacturerRepository;



@RestController
@RequestMapping("/api/admin/manufacturers")
public class AdminManufacturerController {
    @Autowired
    private ManufacturerRepository manufacturerRepository;

    // Lấy danh sách đã có 
    @GetMapping
    public ResponseEntity<?> getAllManufacturers() {
        return ResponseEntity.ok(manufacturerRepository.findAll());
    }

    // @PostMapping
    // public String createManufacturer(@RequestBody String manufacturer) {
    //     //TODO: process POST request
        
    //     return ResponseEntity.ok(manufacturerRepository.save(manufacturer));
    // }

    // @PutMapping("path/{id}")
    // public String putMethodName(@PathVariable String id, @RequestBody String entity) {
    //     //TODO: process PUT request
        
    //     return entity;
    // }
    

}
