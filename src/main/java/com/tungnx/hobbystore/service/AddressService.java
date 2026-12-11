package com.tungnx.hobbystore.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.dto.AddressDTO;
import com.tungnx.hobbystore.entity.Address;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.exception.ForbiddenException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.AddressRepository;

@Service
public class AddressService {

    private final AddressRepository addressRepository;
    private final CurrentUserService currentUserService;

    public AddressService(AddressRepository addressRepository, CurrentUserService currentUserService) {
        this.addressRepository = addressRepository;
        this.currentUserService = currentUserService;
    }

    public List<AddressDTO> getMyAddresses() {
        User user = currentUserService.requireCurrentUser();
        return addressRepository.findByUserId(user.getId()).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public AddressDTO addAddress(AddressDTO request) {
        User user = currentUserService.requireCurrentUser();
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
        User user = currentUserService.requireCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy địa chỉ"));

        if (!address.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("Bạn không có quyền thao tác địa chỉ này");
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
        User user = currentUserService.requireCurrentUser();
        Address address = addressRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy địa chỉ"));
        
        if (!address.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("Bạn không có quyền thao tác địa chỉ này");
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
