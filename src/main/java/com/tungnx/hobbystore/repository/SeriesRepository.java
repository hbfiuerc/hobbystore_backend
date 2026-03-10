package com.tungnx.hobbystore.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.tungnx.hobbystore.entity.Series;

@Repository
public interface SeriesRepository extends JpaRepository<Series, Long> {
}