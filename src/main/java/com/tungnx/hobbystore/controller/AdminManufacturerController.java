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

import com.tungnx.hobbystore.entity.Manufacturer;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.ManufacturerRepository;
import com.tungnx.hobbystore.repository.ProductRepository;



@RestController
@RequestMapping("/api/admin/manufacturers")
public class AdminManufacturerController {
    @Autowired
    private ManufacturerRepository manufacturerRepository;

    @Autowired
    private ProductRepository productRepository;    

    @GetMapping
    public ResponseEntity<?> getAllManufacturers() {
        return ResponseEntity.ok(manufacturerRepository.findAll());
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> createManufacturer(@RequestBody Manufacturer manufacturer) {     
        return ResponseEntity.ok(manufacturerRepository.save(manufacturer));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> updateManufacturer(@PathVariable Long id, @RequestBody Manufacturer manufacturerDetails) {
        Manufacturer manufacturer = manufacturerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hãng sản xuất"));
        manufacturer.setName(manufacturerDetails.getName());
        
        return ResponseEntity.ok(manufacturerRepository.save(manufacturer));
    }

    // @DeleteMapping("/{id}")
    // @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    // public ResponseEntity<?> deleteManufacturer(@PathVariable Long id) {
    //     if(productRepository.existsByManufacturerId(id)) {
    //         return ResponseEntity.badRequest().body("Không thể xóa nhà sản xuất vì vẫn còn sản phẩm thuộc nhà sản xuất này");
    //     }
    //     manufacturerRepository.deleteById(id);
    //     return ResponseEntity.ok("Đã xóa nhà sản xuất");
    // }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> hideManufacturer(@PathVariable Long id) {
        Manufacturer m = manufacturerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hãng sản xuất"));
        m.setEnabled(false); // Ẩn đi
        manufacturerRepository.save(m);
        return ResponseEntity.ok("Đã ẩn hãng sản xuất");
    }

    @PutMapping("/{id}/restore")
    public ResponseEntity<?> restoreManufacturer(@PathVariable Long id) {
        Manufacturer m = manufacturerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hãng sản xuất"));
        m.setEnabled(true); // Hiện lại
        manufacturerRepository.save(m);
        return ResponseEntity.ok("Đã khôi phục hãng sản xuất");
    }
    

}
