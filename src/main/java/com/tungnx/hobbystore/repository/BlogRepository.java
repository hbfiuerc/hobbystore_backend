package com.tungnx.hobbystore.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.tungnx.hobbystore.entity.Blog;

@Repository
public interface BlogRepository extends JpaRepository<Blog, Long> {

    
    List<Blog> findByIsPublishedTrue();

    
    List<Blog> findByIsPublishedTrueOrderByCreatedAtDesc();
}