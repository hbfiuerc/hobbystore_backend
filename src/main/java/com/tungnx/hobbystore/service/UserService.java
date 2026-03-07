package com.tungnx.hobbystore.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.dto.UserProfileDTO;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.UserRepository;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    // Lấy thông tin profile
    public UserProfileDTO getProfile() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        UserProfileDTO dto = new UserProfileDTO();
        dto.setFullName(user.getFullName());
        dto.setPhone(user.getPhone_number());
        dto.setAddress(user.getAddress()); 
        dto.setEmail(user.getEmail());
        dto.setAvatarUrl(user.getAvatarUrl());
        return dto;
    }

    // Cập nhật profile (FR3)
    public UserProfileDTO updateProfile(UserProfileDTO request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        user.setFullName(request.getFullName());
        user.setPhone_number(request.getPhone());
        user.setAddress(request.getAddress());
        // user.setAddress(request.getAddress()); // Nếu có field này
        // Lưu ý: AvatarUrl nếu có gửi lên thì update, không thì thôi
        if (request.getAvatarUrl() != null && !request.getAvatarUrl().isEmpty()) {
            user.setAvatarUrl(request.getAvatarUrl());
        }
        
        userRepository.save(user);
        return request;
    }
}
