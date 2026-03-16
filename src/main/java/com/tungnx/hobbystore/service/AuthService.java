package com.tungnx.hobbystore.service;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    // Xử lý Đăng ký
    public String register(RegisterRequest request) {
        // Kiểm tra trùng lặp
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new RuntimeException("Username đã tồn tại!");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email đã tồn tại!");
        }

        // Tạo User mới
        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setFullName(request.getFullName());
        user.setPhone_number(request.getPhoneNumber());
        
        // Mã hóa mật khẩu trước khi lưu (NFR3)
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        // Gán quyền mặc định là USER
        Role roles = roleRepository.findByName("ROLE_USER").get(); 
        user.setRoles(Collections.singleton(roles));

        userRepository.save(user);
        return "Đăng ký thành công!";
    }

    // Xử lý Đăng nhập
    public String login(LoginRequest request) {
        
         
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException("Email không tồn tại trong hệ thống!"));

        //Xác thực Username từ DB để kiểm tra mật khẩu
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        user.getUsername(), 
                        request.getPassword()
                )
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        // SINH TOKEN
        String token = jwtTokenProvider.generateToken(authentication);

        // Trả về Token cho client
        return token;
    }

    @Transactional
    public String googleLogin(Map<String, Object> googleInfo) {
        String email = (String) googleInfo.get("email");
        String name = (String) googleInfo.get("name");
        String picture = (String) googleInfo.get("picture");

        // Tìm user trong Database theo email
        Optional<User> userOptional = userRepository.findByEmail(email);
        User user;

        if (userOptional.isPresent()) {
            // NẾU ĐÃ CÓ TÀI KHOẢN: Lấy thông tin ra
            user = userOptional.get();
        } else {
            // NẾU CHƯA CÓ: Tạo tài khoản mới hoàn toàn tự động
            user = new User();
            user.setEmail(email);
            
            // Lấy phần trước @ làm username 
            String username = email.substring(0, email.indexOf("@"));
            user.setUsername(username);
            user.setFullName(name);
            user.setAvatarUrl(picture);
            
            // Tạo mật khẩu ngẫu nhiên cực khó đoán để bảo mật (vì khách đăng nhập qua Google)
            user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));

            // Gán quyền mặc định là USER
            Role userRole = roleRepository.findByName("ROLE_USER")
                    .orElseThrow(() -> new RuntimeException("Lỗi: Không tìm thấy quyền USER trong DB."));
            Set<Role> roles = new HashSet<>();
            roles.add(userRole);
            user.setRoles(roles);

            // Lưu vào DB
            user = userRepository.save(user);
        }

        // Sinh JWT Token bằng JwtUtils 
        return jwtTokenProvider.generateTokenFromUsername(user.getUsername());
    }
}