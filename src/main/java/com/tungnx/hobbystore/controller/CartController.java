package com.tungnx.hobbystore.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.dto.CartItemRequest;
import com.tungnx.hobbystore.entity.Cart;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.service.CartService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/cart") 
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final UserRepository userRepository;

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy User"));
    }

    @GetMapping
    public ResponseEntity<?> getMyCart() {
        Cart cart = cartService.getCartByUser(getCurrentUser().getId());
        return ResponseEntity.ok(cart.getCartItems());
    }

    @PostMapping("/add")
    public ResponseEntity<?> addToCart(@RequestBody CartItemRequest request) {
        cartService.addToCart(getCurrentUser().getId(), request);
        return ResponseEntity.ok("Đã thêm vào giỏ hàng");
    }

    @DeleteMapping("/remove/{itemId}")
    public ResponseEntity<?> removeItem(@PathVariable Long itemId) {
        cartService.removeCartItem(itemId);
        return ResponseEntity.ok("Đã xóa sản phẩm khỏi giỏ");
    }
}