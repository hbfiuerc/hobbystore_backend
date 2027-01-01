package com.tungnx.hobbystore.service;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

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

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        return toUserDetails(userRepository.findByUsername(username));
    }

    public UserDetails loadUserForPasswordLogin(String identifier) {
        if (identifier.contains("@")) {
            return toUserDetails(userRepository.findByEmailIgnoreCase(identifier)
                    .or(() -> userRepository.findByUsername(identifier)));
        }

        return loadUserByUsername(identifier);
    }

    private UserDetails toUserDetails(Optional<User> match) {
        User user = match.orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản"));

        Set<GrantedAuthority> authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority(role.getName()))
                .collect(Collectors.toSet());

        return new org.springframework.security.core.userdetails.User(
                user.getUsername(), user.getPassword(), user.getEnabled(), true, true, true, authorities);
    }
}
