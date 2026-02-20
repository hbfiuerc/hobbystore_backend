package com.tungnx.hobbystore.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.dto.AddressDTO;
import com.tungnx.hobbystore.entity.Address;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.AddressRepository;
import com.tungnx.hobbystore.repository.UserRepository;

@Service
public class AddressService {

    @Autowired private AddressRepository addressRepository;
    @Autowired private UserRepository userRepository;

    // Lấy User hiện tại (Helper)
    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    // 1. Lấy danh sách địa chỉ
    public List<AddressDTO> getMyAddresses() {
        User user = getCurrentUser();
        return addressRepository.findByUserId(user.getId()).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    // 2. Thêm địa chỉ mới
    @Transactional
    public AddressDTO addAddress(AddressDTO request) {
        User user = getCurrentUser();
        List<Address> existingAddresses = addressRepository.findByUserId(user.getId());

        Address address = new Address();
        address.setUser(user);
        
        // Nếu đây là địa chỉ đầu tiên -> Tự động set mặc định
        if (existingAddresses.isEmpty()) {
            address.setIsDefault(true);
        } else {
            // Nếu user yêu cầu đây là mặc định -> Bỏ mặc định các cái cũ
            if (Boolean.TRUE.equals(request.getIsDefault())) {
                existingAddresses.forEach(a -> {
                    a.setIsDefault(false);
                    addressRepository.save(a);
                });
                address.setIsDefault(true);
            } else {
                address.setIsDefault(false);
            }
        }

        mapDtoToEntity(request, address);
        return convertToDTO(addressRepository.save(address));
    }

    // 3. Sửa địa chỉ
    @Transactional
    public AddressDTO updateAddress(Long id, AddressDTO request) {
        User user = getCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Address not found"));

        // Bảo mật: Không cho sửa địa chỉ của người khác
        if (!address.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized access");
        }

        // Logic đổi mặc định
        if (Boolean.TRUE.equals(request.getIsDefault()) && !address.getIsDefault()) {
            List<Address> allAddresses = addressRepository.findByUserId(user.getId());
            allAddresses.forEach(a -> {
                a.setIsDefault(false);
                addressRepository.save(a);
            });
            address.setIsDefault(true);
        }

        mapDtoToEntity(request, address);
        return convertToDTO(addressRepository.save(address));
    }

    // 4. Xóa địa chỉ
    public void deleteAddress(Long id) {
        User user = getCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Address not found"));
        
        if (!address.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized access");
        }
        addressRepository.delete(address);
    }

    // Helper functions
    private void mapDtoToEntity(AddressDTO dto, Address entity) {
        entity.setRecipientName(dto.getRecipientName());
        entity.setPhone(dto.getPhone());
        entity.setAddressLine(dto.getAddressLine());
        entity.setCity(dto.getCity());
        entity.setDistrict(dto.getDistrict());
    }

    private AddressDTO convertToDTO(Address entity) {
        AddressDTO dto = new AddressDTO();
        dto.setId(entity.getId());
        dto.setRecipientName(entity.getRecipientName());
        dto.setPhone(entity.getPhone());
        dto.setAddressLine(entity.getAddressLine());
        dto.setCity(entity.getCity());
        dto.setDistrict(entity.getDistrict());
        dto.setIsDefault(entity.getIsDefault());
        return dto;
    }
}