package com.tungnx.hobbystore.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.dto.AddressDTO;
import com.tungnx.hobbystore.service.AddressService;

@RestController
@RequestMapping("/api/users/addresses")
public class AddressController {

    @Autowired
    private AddressService addressService;

    // Lấy danh sách: GET /api/users/addresses
    @GetMapping
    public ResponseEntity<?> getMyAddresses() {
        return ResponseEntity.ok(addressService.getMyAddresses());
    }

    // Thêm mới: POST /api/users/addresses
    @PostMapping
    public ResponseEntity<?> addAddress(@RequestBody AddressDTO request) {
        return ResponseEntity.ok(addressService.addAddress(request));
    }

    // Cập nhật: PUT /api/users/addresses/{id}
    @PutMapping("/{id}")
    public ResponseEntity<?> updateAddress(@PathVariable Long id, @RequestBody AddressDTO request) {
        return ResponseEntity.ok(addressService.updateAddress(id, request));
    }

    // Xóa: DELETE /api/users/addresses/{id}
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteAddress(@PathVariable Long id) {
        addressService.deleteAddress(id);
        return ResponseEntity.ok("Deleted successfully");
    }
}
