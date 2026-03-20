package com.tungnx.hobbystore.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.Review;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.ReviewRepository;
import com.tungnx.hobbystore.repository.UserRepository;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    @Autowired private ReviewRepository reviewRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || "anonymousUser".equals(authentication.getPrincipal())) {
            return null;
        }
        return userRepository.findByUsername(authentication.getName()).orElse(null);
    }

    // 1. Lấy danh sách đánh giá của 1 sản phẩm (Ai cũng xem được)
    @GetMapping("/product/{productId}")
    public ResponseEntity<?> getProductReviews(@PathVariable Long productId) {
        List<Review> reviews = reviewRepository.findByProductIdOrderByCreatedAtDesc(productId);
        
        // Map lại dữ liệu cho Frontend dễ đọc (giấu thông tin mật của User)
        List<Map<String, Object>> result = new ArrayList<>();
        for (Review r : reviews) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", r.getId());
            map.put("username", r.getUser().getUsername());
            map.put("fullName", r.getUser().getFullName() != null ? r.getUser().getFullName() : "Khách hàng");
            map.put("rating", r.getRating());
            map.put("comment", r.getComment());
            map.put("createdAt", r.getCreatedAt());
            result.add(map);
        }
        return ResponseEntity.ok(result);
    }

    // 2. Kiểm tra xem User hiện tại có được phép đánh giá không
    @GetMapping("/can-review/{productId}")
    public ResponseEntity<Boolean> canReview(@PathVariable Long productId) {
        User user = getCurrentUser();
        if (user == null) return ResponseEntity.ok(false); // Chưa đăng nhập

        // Kiểm tra 1: Đã mua hàng chưa?
        boolean hasPurchased = orderRepository.hasUserPurchasedProduct(user.getId(), productId);
        // Kiểm tra 2: Đã từng review món này chưa? (Tùy bạn, nếu cho phép review nhiều lần thì xóa dòng này)
        boolean hasReviewed = reviewRepository.existsByUserIdAndProductId(user.getId(), productId);

        return ResponseEntity.ok(hasPurchased && !hasReviewed);
    }

    // 3. Đăng đánh giá mới
    @PostMapping
    public ResponseEntity<?> submitReview(@RequestBody Map<String, Object> payload) {
        User user = getCurrentUser();
        if (user == null) return ResponseEntity.status(401).body("Vui lòng đăng nhập!");

        Long productId = Long.valueOf(payload.get("productId").toString());
        Integer rating = Integer.valueOf(payload.get("rating").toString());
        String comment = payload.get("comment").toString();

        if (!orderRepository.hasUserPurchasedProduct(user.getId(), productId)) {
            return ResponseEntity.status(403).body("Bạn chỉ có thể đánh giá sản phẩm đã mua!");
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));

        Review review = new Review();
        review.setUser(user);
        review.setProduct(product);
        review.setRating(rating);
        review.setComment(comment);
        reviewRepository.save(review);

        return ResponseEntity.ok("Đánh giá thành công!");
    }
}