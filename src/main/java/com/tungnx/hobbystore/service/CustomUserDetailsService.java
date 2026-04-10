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

        
        if (loginIdentifier != null && loginIdentifier.contains("@")) {
            userOptional = userRepository.findByEmail(loginIdentifier);
        } else {
            userOptional = userRepository.findByUsername(loginIdentifier);
        }

        User user = userOptional.orElseThrow(() -> 
                new UsernameNotFoundException("Không tìm thấy người dùng với thông tin: " + loginIdentifier));

        Set<GrantedAuthority> authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority(role.getName()))
                .collect(Collectors.toSet());

        return new org.springframework.security.core.userdetails.User(
            user.getUsername(), 
            user.getPassword(),
            user.getEnabled(),       
            true,                   
            true,                   
            true,                  
            authorities            
    );
    }
}