package com.tungnx.hobbystore.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.entity.Address;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.AddressRepository;
import com.tungnx.hobbystore.repository.UserRepository;

@RestController
@RequestMapping("/api/addresses")
public class AddressController {

    @Autowired
    private AddressRepository addressRepository;

    @Autowired
    private UserRepository userRepository;

    
    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy User"));
    }

    
    @GetMapping
    public ResponseEntity<List<Address>> getMyAddresses() {
        User user = getCurrentUser();
        return ResponseEntity.ok(addressRepository.findByUserIdOrderByIsDefaultDesc(user.getId()));
    }

    
    @PostMapping
    @Transactional
    public ResponseEntity<?> addAddress(@RequestBody Address address) {
        User user = getCurrentUser();
        address.setUser(user);

        List<Address> existing = addressRepository.findByUserIdOrderByIsDefaultDesc(user.getId());
        
        // Nếu đầu tiên, tự động cho nó làm mặc định
        if (existing.isEmpty()) {
            address.setIsDefault(true);
        } else if (address.getIsDefault() != null && address.getIsDefault()) {
            // Nếu chọn mặc định tắt cái cũ 
            addressRepository.resetDefaultAddressForUser(user.getId());
        } else {
            address.setIsDefault(false);
        }

        return ResponseEntity.ok(addressRepository.save(address));
    }

    
    @PutMapping("/{id}/set-default")
    @Transactional
    public ResponseEntity<?> setDefault(@PathVariable Long id) {
        User user = getCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy địa chỉ"));

        if (!address.getUser().getId().equals(user.getId())) {
            return ResponseEntity.status(403).body("Không có quyền!");
        }

        
        addressRepository.resetDefaultAddressForUser(user.getId());
        address.setIsDefault(true);
        
        return ResponseEntity.ok(addressRepository.save(address));
    }

    
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteAddress(@PathVariable Long id) {
        User user = getCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy địa chỉ"));

        if (!address.getUser().getId().equals(user.getId())) {
            return ResponseEntity.status(403).body("Không có quyền!");
        }

        addressRepository.delete(address);
        return ResponseEntity.ok("Đã xóa địa chỉ");
    }
}