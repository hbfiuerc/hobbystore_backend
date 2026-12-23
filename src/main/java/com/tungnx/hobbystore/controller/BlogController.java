package com.tungnx.hobbystore.controller;

import java.util.Collections;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.entity.Blog;
import com.tungnx.hobbystore.repository.BlogRepository; 
import com.tungnx.hobbystore.service.BlogContentGenerationService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/blogs")
public class BlogController {

    private final BlogRepository blogRepository;
    private final BlogContentGenerationService blogContentGenerationService;

    public BlogController(
            BlogRepository blogRepository,
            BlogContentGenerationService blogContentGenerationService) {
        this.blogRepository = blogRepository;
        this.blogContentGenerationService = blogContentGenerationService;
    }

    @GetMapping
    public ResponseEntity<?> getPublishedBlogs() {
        return ResponseEntity.ok(blogRepository.findByIsPublishedTrueOrderByCreatedAtDesc());
    }

    @PostMapping("/generate")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> generateContent(@Valid @RequestBody GenerateBlogRequest payload) {
        String aiContent = blogContentGenerationService.generate(payload.prompt());
        return ResponseEntity.ok(Collections.singletonMap("content", aiContent));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> saveBlog(@RequestBody Blog blog) {
        return ResponseEntity.ok(blogRepository.save(blog));
    }

    @GetMapping("/all")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> getAllBlogs() {
        return ResponseEntity.ok(blogRepository.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getBlogById(@PathVariable Long id) {
        return blogRepository.findById(id)
                .filter(Blog::isPublished)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
    public ResponseEntity<?> deleteBlog(@PathVariable Long id) {
        blogRepository.deleteById(id);
        return ResponseEntity.ok(Collections.singletonMap("message", "Đã xóa thành công!"));
    }

    public record GenerateBlogRequest(
            @NotBlank(message = "Chủ đề bài viết không được để trống")
            @Size(max = 500, message = "Chủ đề bài viết không được vượt quá 500 ký tự")
            String prompt) {
    }
}
