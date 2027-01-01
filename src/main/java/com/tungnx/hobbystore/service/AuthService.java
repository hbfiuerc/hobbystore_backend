package com.tungnx.hobbystore.service;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.dto.JwtResponse;
import com.tungnx.hobbystore.dto.LoginRequest;
import com.tungnx.hobbystore.dto.RegisterRequest;
import com.tungnx.hobbystore.entity.Role;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.ForbiddenException;
import com.tungnx.hobbystore.repository.RoleRepository;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.security.JwtTokenProvider;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public String register(RegisterRequest request) {
        String username = request.getUsername().trim();
        String email = normalizeEmail(request.getEmail());
        if (userRepository.existsByUsername(username)) {
            throw new BadRequestException("Username đã tồn tại");
        }
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email đã tồn tại");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(request.getFullName());
        user.setPhone_number(request.getPhoneNumber());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        Role role = roleRepository.findByName("ROLE_USER")
                .orElseThrow(() -> new IllegalStateException("ROLE_USER chưa được khởi tạo"));
        user.setRoles(Collections.singleton(role));
        userRepository.save(user);
        return "Đăng ký thành công";
    }

    public JwtResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername().trim(), request.getPassword()));
        org.springframework.security.core.userdetails.User principal =
                (org.springframework.security.core.userdetails.User) authentication.getPrincipal();
        User user = userRepository.findByUsername(principal.getUsername())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy tài khoản sau khi xác thực"));
        List<String> roles = principal.getAuthorities().stream().map(a -> a.getAuthority()).toList();
        return new JwtResponse(
                jwtTokenProvider.generateToken(authentication),
                user.getId(), user.getUsername(), user.getEmail(), roles);
    }

    @Transactional
    public GoogleLoginResult googleLogin(Map<String, Object> googleInfo) {
        String email = normalizeEmail((String) googleInfo.get("email"));
        String name = (String) googleInfo.get("name");
        String picture = (String) googleInfo.get("picture");

        Optional<User> existing = userRepository.findByEmail(email);
        User user;
        if (existing.isPresent()) {
            user = existing.get();
            if (Boolean.FALSE.equals(user.getEnabled())) {
                throw new ForbiddenException("Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên");
            }
        } else {
            user = new User();
            user.setEmail(email);
            user.setUsername(uniqueUsername(email.substring(0, email.indexOf('@'))));
            user.setFullName(name);
            user.setAvatarUrl(picture);
            user.setEnabled(true);
            user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
            Role role = roleRepository.findByName("ROLE_USER")
                    .orElseThrow(() -> new IllegalStateException("ROLE_USER chưa được khởi tạo"));
            user.setRoles(Collections.singleton(role));
            user = userRepository.save(user);
        }

        List<String> roles = user.getRoles().stream().map(Role::getName).toList();
        String token = jwtTokenProvider.generateTokenFromUsername(user.getUsername());
        return new GoogleLoginResult(token, user.getUsername(), user.getEmail(), roles);
    }

    @Transactional
    public void resetPassword(String email, String newPassword) {
        User user = userRepository.findByEmailIgnoreCase(normalizeEmail(email))
                .orElseThrow(() -> new BadRequestException("Yêu cầu đặt lại mật khẩu không hợp lệ"));
        user.setPassword(passwordEncoder.encode(newPassword));
    }

    private String uniqueUsername(String baseValue) {
        String sanitized = baseValue.replaceAll("[^A-Za-z0-9._-]", "");
        if (sanitized.length() < 3) {
            sanitized = "google-user";
        }
        String candidate = sanitized;
        int suffix = 1;
        while (userRepository.existsByUsername(candidate)) {
            candidate = sanitized + "-" + suffix++;
        }
        return candidate;
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new BadRequestException("Email không hợp lệ");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public record GoogleLoginResult(String accessToken, String username, String email, List<String> roles) {
    }
}
