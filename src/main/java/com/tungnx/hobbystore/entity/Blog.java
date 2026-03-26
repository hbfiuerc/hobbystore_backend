package com.tungnx.hobbystore.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "blogs")
public class Blog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    private String thumbnail; 

    @Column(columnDefinition = "LONGTEXT", nullable = false)
    private String content;

    private String author; 

    private boolean isPublished = false;

    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}