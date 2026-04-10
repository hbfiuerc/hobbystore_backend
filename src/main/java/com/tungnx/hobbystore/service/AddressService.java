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

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    public List<AddressDTO> getMyAddresses() {
        User user = getCurrentUser();
        return addressRepository.findByUserId(user.getId()).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public AddressDTO addAddress(AddressDTO request) {
        User user = getCurrentUser();
        List<Address> existingAddresses = addressRepository.findByUserId(user.getId());

        Address address = new Address();
        address.setUser(user);
        
        
        if (existingAddresses.isEmpty()) {
            address.setIsDefault(true);
        } else {
            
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

    @Transactional
    public AddressDTO updateAddress(Long id, AddressDTO request) {
        User user = getCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Address not found"));

        if (!address.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized access");
        }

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

    public void deleteAddress(Long id) {
        User user = getCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Address not found"));
        
        if (!address.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized access");
        }
        addressRepository.delete(address);
    }

    private void mapDtoToEntity(AddressDTO dto, Address entity) {
        entity.setRecipientName(dto.getRecipientName());
        entity.setPhoneNumber(dto.getPhone());
        entity.setAddressLine(dto.getAddressLine());
        entity.setCity(dto.getCity());
        entity.setDistrict(dto.getDistrict());
    }

    private AddressDTO convertToDTO(Address entity) {
        AddressDTO dto = new AddressDTO();
        dto.setId(entity.getId());
        dto.setRecipientName(entity.getRecipientName());
        dto.setPhone(entity.getPhoneNumber());
        dto.setAddressLine(entity.getAddressLine());
        dto.setCity(entity.getCity());
        dto.setDistrict(entity.getDistrict());
        dto.setIsDefault(entity.getIsDefault());
        return dto;
    }
}