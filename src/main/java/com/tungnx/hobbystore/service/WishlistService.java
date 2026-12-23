package com.tungnx.hobbystore.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.entity.Wishlist;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.WishlistRepository;

@Service
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;
    private final CurrentUserService currentUserService;

    public WishlistService(
            WishlistRepository wishlistRepository,
            ProductRepository productRepository,
            ProductService productService,
            CurrentUserService currentUserService) {
        this.wishlistRepository = wishlistRepository;
        this.productRepository = productRepository;
        this.productService = productService;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public boolean contains(Long productId) {
        User user = currentUserService.requireCurrentUser();
        return wishlistRepository.existsByUserIdAndProductId(user.getId(), productId);
    }

    @Transactional
    public Map<String, Boolean> toggle(Long productId) {
        User user = currentUserService.requireCurrentUser();
        boolean exists = wishlistRepository.existsByUserIdAndProductId(user.getId(), productId);
        if (exists) {
            wishlistRepository.deleteByUserIdAndProductId(user.getId(), productId);
            return Map.of("wishlisted", false);
        }

        Product product = productRepository.findById(productId)
                .filter(item -> !Boolean.TRUE.equals(item.getIsDeleted()))
                .orElseThrow(() -> new NotFoundException("Sản phẩm không tồn tại hoặc đã ngừng bán"));
        Wishlist wishlist = new Wishlist();
        wishlist.setUserId(user.getId());
        wishlist.setProductId(product.getId());
        wishlistRepository.save(wishlist);
        return Map.of("wishlisted", true);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMyWishlist(String languageCode) {
        User user = currentUserService.requireCurrentUser();
        return productService.getWishlistProducts(user.getId(), languageCode);
    }
}
