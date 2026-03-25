package com.tungnx.hobbystore.service;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.UserRepository;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String loginIdentifier) throws UsernameNotFoundException {
        
        Optional<User> userOptional;

        // KIỂM TRA THÔNG MINH: Nếu chuỗi nhập vào có chữ '@', ưu tiên tìm theo Email.
        // Ngược lại, tìm theo Username.
        if (loginIdentifier != null && loginIdentifier.contains("@")) {
            userOptional = userRepository.findByEmail(loginIdentifier);
        } else {
            userOptional = userRepository.findByUsername(loginIdentifier);
        }

        // Lấy User ra, nếu không thấy thì ném lỗi
        User user = userOptional.orElseThrow(() -> 
                new UsernameNotFoundException("Không tìm thấy người dùng với thông tin: " + loginIdentifier));

        // Lấy danh sách Quyền (Roles)
        Set<GrantedAuthority> authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority(role.getName()))
                .collect(Collectors.toSet());

        // Trả về UserDetails cho Spring Security
        return new org.springframework.security.core.userdetails.User(
                user.getUsername(), // Chú ý: Spring Security luôn coi thuộc tính chính là username
                user.getPassword(),
                authorities
        );
    }
}