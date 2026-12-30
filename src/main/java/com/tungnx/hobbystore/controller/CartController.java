package com.tungnx.hobbystore.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.dto.CartItemRequest;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.service.CartService;
import com.tungnx.hobbystore.service.CurrentUserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;
    private final CurrentUserService currentUserService;

    public CartController(CartService cartService, CurrentUserService currentUserService) {
        this.cartService = cartService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public ResponseEntity<?> getMyCart(@RequestParam(defaultValue = "vi") String lang) {
        User user = currentUserService.requireCurrentUser();
        return ResponseEntity.ok(cartService.getCartItems(user.getId(), lang));
    }

    @PostMapping("/add")
    public ResponseEntity<String> addToCart(@Valid @RequestBody CartItemRequest request) {
        User user = currentUserService.requireCurrentUser();
        cartService.addToCart(user.getId(), request);
        return ResponseEntity.ok("Đã thêm vào giỏ hàng");
    }

    @DeleteMapping("/remove/{itemId}")
    public ResponseEntity<String> removeItem(@PathVariable Long itemId) {
        User user = currentUserService.requireCurrentUser();
        cartService.removeCartItem(user.getId(), itemId);
        return ResponseEntity.ok("Đã xóa sản phẩm khỏi giỏ");
    }
}
