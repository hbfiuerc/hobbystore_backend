package com.tungnx.hobbystore.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tungnx.hobbystore.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    @Query("SELECT p FROM Product p JOIN p.translations t WHERE t.id.languageCode = :lang AND LOWER(t.name) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<Product> searchProducts(@Param("keyword") String keyword, @Param("lang") String lang);

    public boolean existsByCategoryId(Long id);

    public boolean existsByManufacturerId(Long id);

    public boolean existsBySeriesId(Long id);

    @Query("SELECT p FROM Product p WHERE p.id IN (SELECT w.productId FROM Wishlist w WHERE w.userId = :userId)")
    List<Product> findProductsInWishlist(@Param("userId") Long userId);
}
