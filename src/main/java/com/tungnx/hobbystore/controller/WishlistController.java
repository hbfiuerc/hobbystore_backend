package com.tungnx.hobbystore.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.entity.Wishlist;
import com.tungnx.hobbystore.exception.UnauthorizedException;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.repository.WishlistRepository;

@RestController
@RequestMapping("/api/wishlists")
public class WishlistController {

    @Autowired
    private WishlistRepository wishlistRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private com.tungnx.hobbystore.repository.ProductRepository productRepository;

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException("Tài khoản không còn tồn tại"));
    }

    @GetMapping("/check")
    public ResponseEntity<?> checkWishlist(@RequestParam Long productId) {
        User user = getCurrentUser();
        return ResponseEntity.ok(wishlistRepository.existsByUserIdAndProductId(user.getId(), productId));
    }

    @PostMapping("/toggle")
    @Transactional
    public ResponseEntity<?> toggleWishlist(@RequestParam Long productId) {
        User user = getCurrentUser();
        
        boolean exists = wishlistRepository.existsByUserIdAndProductId(user.getId(), productId);
        if (exists) {
            wishlistRepository.deleteByUserIdAndProductId(user.getId(), productId);
            return ResponseEntity.ok("Removed");
        } else {
            if (!productRepository.existsById(productId)) {
                return ResponseEntity.badRequest().body("Sản phẩm không tồn tại");
            }
            Wishlist w = new Wishlist();
            w.setUserId(user.getId());
            w.setProductId(productId);
            wishlistRepository.save(w);
            return ResponseEntity.ok("Added");
        }
    }

    @GetMapping("/my-wishlist")
    public ResponseEntity<?> getMyWishlist() {
        User user = getCurrentUser(); 
        return ResponseEntity.ok(productRepository.findProductsInWishlist(user.getId()));
    }
}
