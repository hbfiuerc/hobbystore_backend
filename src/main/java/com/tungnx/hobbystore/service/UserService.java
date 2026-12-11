package com.tungnx.hobbystore.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.dto.UserProfileDTO;
import com.tungnx.hobbystore.entity.User;

@Service
public class UserService {

    private final CurrentUserService currentUserService;

    public UserService(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public UserProfileDTO getProfile() {
        return toDto(currentUserService.requireCurrentUser());
    }

    @Transactional
    public UserProfileDTO updateProfile(UserProfileDTO request) {
        User user = currentUserService.requireCurrentUser();

        user.setFullName(request.getFullName());
        user.setPhone_number(request.getPhone());
        user.setAddress(request.getAddress());
        if (request.getAvatarUrl() != null && !request.getAvatarUrl().isBlank()) {
            user.setAvatarUrl(request.getAvatarUrl());
        }

        // Email is the login/recovery identity and must not be silently changed here.
        return toDto(user);
    }

    private UserProfileDTO toDto(User user) {
        UserProfileDTO dto = new UserProfileDTO();
        dto.setFullName(user.getFullName());
        dto.setPhone(user.getPhone_number());
        dto.setAddress(user.getAddress());
        dto.setEmail(user.getEmail());
        dto.setAvatarUrl(user.getAvatarUrl());
        return dto;
    }
}
