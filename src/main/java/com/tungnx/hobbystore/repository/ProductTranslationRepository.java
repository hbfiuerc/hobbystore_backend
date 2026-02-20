package com.tungnx.hobbystore.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.ProductTranslationKey;

public interface ProductTranslationRepository extends JpaRepository<ProductTranslation, ProductTranslationKey>{

}
