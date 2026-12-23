package com.tungnx.hobbystore.controller;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.dto.AdminUserDTO;
import com.tungnx.hobbystore.entity.Role;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.RoleRepository;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.UserRepository;

import lombok.Data;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private OrderRepository orderRepository;

    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> getAllUsers(@RequestParam(defaultValue = "") String keyword) {
        List<AdminUserDTO> users = userRepository.searchForAdmin(keyword.trim()).stream()
                .map(this::toAdminUserDto)
                .toList();
        return ResponseEntity.ok(users);
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> createUser(@RequestBody UserCreateDTO request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            return ResponseEntity.badRequest().body("Tên đăng nhập đã tồn tại!");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            return ResponseEntity.badRequest().body("Email đã tồn tại!");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        user.setPhone_number(request.getPhone_number());
        user.setEnabled(true);
        
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        Role role = roleRepository.findByName(request.getRole())
                .orElseThrow(() -> new BadRequestException("Không tìm thấy Role: " + request.getRole()));
        user.setRoles(Set.of(role));

        userRepository.save(user);
        return ResponseEntity.ok("Tạo người dùng thành công!");
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        if (!userRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        try {
            userRepository.deleteById(id);
            return ResponseEntity.ok("Đã xóa người dùng thành công");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Không thể xóa user này (Do dính khóa ngoại đơn hàng)");
        }
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> toggleUserStatus(@PathVariable Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy người dùng"));
        
        if (user.getUsername().equals("admin")) {
            return ResponseEntity.badRequest().body("Không thể khóa tài khoản Admin hệ thống!");
        }

        boolean enabled = !Boolean.TRUE.equals(user.getEnabled());
        user.setEnabled(enabled);
        user.setLockReason(enabled ? null : "Khóa thủ công bởi quản trị viên");
        user.setLockedAt(enabled ? null : LocalDateTime.now());
        userRepository.save(user);
        
        String message = user.getEnabled() ? "Đã mở khóa tài khoản" : "Đã khóa tài khoản";
        return ResponseEntity.ok(message);
    }

    private AdminUserDTO toAdminUserDto(User user) {
        long refusalCount = orderRepository.countByUserIdAndStatus(user.getId(), OrderStatus.DELIVERY_REFUSED);
        String riskLevel;
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            riskLevel = refusalCount >= 4 ? "AUTO_LOCKED" : "LOCKED";
        } else if (refusalCount >= 3) {
            riskLevel = "WARNING";
        } else {
            riskLevel = "NORMAL";
        }
        return new AdminUserDTO(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone_number(),
                user.getEnabled(),
                user.getAvatarUrl(),
                user.getRoles().stream().map(Role::getName).sorted().toList(),
                refusalCount,
                riskLevel,
                user.getLockReason(),
                user.getLockedAt());
    }
}

@Data
class UserCreateDTO {
    private String username;
    private String password;
    private String fullName;
    private String email;
    private String phone_number;
    private String role; 
}
