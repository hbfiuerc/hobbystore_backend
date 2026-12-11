package com.tungnx.hobbystore.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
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
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.ForbiddenException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.AddressRepository;
import com.tungnx.hobbystore.service.CurrentUserService;

@RestController
@RequestMapping("/api/addresses")
public class AddressController {

    private final AddressRepository addressRepository;
    private final CurrentUserService currentUserService;

    public AddressController(AddressRepository addressRepository, CurrentUserService currentUserService) {
        this.addressRepository = addressRepository;
        this.currentUserService = currentUserService;
    }

    
    @GetMapping
    public ResponseEntity<List<Address>> getMyAddresses() {
        User user = currentUserService.requireCurrentUser();
        return ResponseEntity.ok(addressRepository.findByUserIdOrderByIsDefaultDesc(user.getId()));
    }

    
    @PostMapping
    @Transactional
    public ResponseEntity<?> addAddress(@RequestBody Address address) {
        User user = currentUserService.requireCurrentUser();
        validateAddress(address);
        address.setId(null);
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
        User user = currentUserService.requireCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy địa chỉ"));

        if (!address.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("Bạn không có quyền thao tác địa chỉ này");
        }

        
        addressRepository.resetDefaultAddressForUser(user.getId());
        address.setIsDefault(true);
        
        return ResponseEntity.ok(addressRepository.save(address));
    }

    
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<?> deleteAddress(@PathVariable Long id) {
        User user = currentUserService.requireCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy địa chỉ"));

        if (!address.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("Bạn không có quyền thao tác địa chỉ này");
        }

        boolean wasDefault = Boolean.TRUE.equals(address.getIsDefault());
        addressRepository.delete(address);
        addressRepository.flush();
        if (wasDefault) {
            addressRepository.findByUserIdOrderByIsDefaultDesc(user.getId()).stream()
                    .findFirst()
                    .ifPresent(next -> next.setIsDefault(true));
        }
        return ResponseEntity.ok("Đã xóa địa chỉ");
    }

    private void validateAddress(Address address) {
        if (address.getRecipientName() == null || address.getRecipientName().isBlank()
                || address.getPhoneNumber() == null || !address.getPhoneNumber().matches("\\d{10,11}")
                || address.getAddressLine() == null || address.getAddressLine().isBlank()
                || address.getCity() == null || address.getCity().isBlank()
                || address.getDistrict() == null || address.getDistrict().isBlank()) {
            throw new BadRequestException("Thông tin địa chỉ không hợp lệ");
        }
    }
}
