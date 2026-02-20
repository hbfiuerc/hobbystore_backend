package com.tungnx.hobbystore.service;

import java.util.Collections;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.dto.LoginRequest;
import com.tungnx.hobbystore.dto.RegisterRequest;
import com.tungnx.hobbystore.entity.Role;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.RoleRepository;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.security.JwtTokenProvider;

@Service
public class AuthService {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    // Xử lý Đăng ký (FR1)
    public String register(RegisterRequest request) {
        // 1. Kiểm tra trùng lặp
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new RuntimeException("Username đã tồn tại!");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email đã tồn tại!");
        }

        // 2. Tạo User mới
        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setFullName(request.getFullName());
        
        // 3. Mã hóa mật khẩu trước khi lưu (NFR3)
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        // 4. Gán quyền mặc định là USER
        Role roles = roleRepository.findByName("ROLE_USER").get(); // Giả sử DB đã có Role này
        user.setRoles(Collections.singleton(roles));

        userRepository.save(user);
        return "Đăng ký thành công!";
    }

    // Xử lý Đăng nhập (FR2)
    public String login(LoginRequest request) {
        // 1. Xác thực (như cũ)
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        // 2. SINH TOKEN (Phần mới thêm vào)
        String token = jwtTokenProvider.generateToken(authentication);

        // 3. Trả về Token cho client
        return token;
    }
}