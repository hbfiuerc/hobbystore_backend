package com.tungnx.hobbystore.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.service.WishlistService;

@RestController
@RequestMapping("/api/wishlists")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping("/check")
    public ResponseEntity<?> checkWishlist(@RequestParam Long productId) {
        return ResponseEntity.ok(wishlistService.contains(productId));
    }

    @PostMapping("/toggle")
    public ResponseEntity<?> toggleWishlist(@RequestParam Long productId) {
        return ResponseEntity.ok(wishlistService.toggle(productId));
    }

    @GetMapping("/my-wishlist")
    public ResponseEntity<?> getMyWishlist(@RequestParam(defaultValue = "vi") String lang) {
        return ResponseEntity.ok(wishlistService.getMyWishlist(lang));
    }
}
