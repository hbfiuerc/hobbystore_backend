package com.tungnx.hobbystore.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.dto.UserProfileDTO;
import com.tungnx.hobbystore.service.UserService;

@RestController
@RequestMapping("/api/users/profile")
public class UserController {
    @Autowired private UserService userService;

    @GetMapping
    public ResponseEntity<?> getProfile() {
        return ResponseEntity.ok(userService.getProfile());
    }

    @PutMapping
    public ResponseEntity<?> updateProfile(@RequestBody UserProfileDTO request) {
        return ResponseEntity.ok(userService.updateProfile(request));
    }

}