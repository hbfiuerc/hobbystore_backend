package com.tungnx.hobbystore.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import com.tungnx.hobbystore.entity.Product;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Product> findBySkuIgnoreCase(String sku);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT p FROM Product p JOIN p.translations t WHERE t.id.languageCode = :lang AND LOWER(t.name) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<Product> searchProducts(@Param("keyword") String keyword, @Param("lang") String lang);

    public boolean existsByCategoryId(Long id);

    public boolean existsByManufacturerId(Long id);

    public boolean existsBySeriesId(Long id);

    @Query("SELECT p FROM Product p WHERE p.id IN (SELECT w.productId FROM Wishlist w WHERE w.userId = :userId)")
    List<Product> findProductsInWishlist(@Param("userId") Long userId);

    @Query("SELECT DISTINCT p FROM Product p LEFT JOIN FETCH p.translations")
    List<Product> findAllWithTranslations();

    @Query("SELECT DISTINCT p FROM Product p LEFT JOIN FETCH p.translations LEFT JOIN FETCH p.category " +
           "WHERE p.isDeleted IS NULL OR p.isDeleted = false")
    List<Product> findAllForAI();

    @Query("SELECT DISTINCT p FROM Product p " +
           "LEFT JOIN FETCH p.translations t " +
           "LEFT JOIN FETCH p.category " +
           "LEFT JOIN FETCH p.manufacturer " +
           "LEFT JOIN FETCH p.series " +
           "WHERE (p.isDeleted IS NULL OR p.isDeleted = false) " +
           "AND (LOWER(p.sku) = LOWER(:reference) OR LOWER(t.name) = LOWER(:reference))")
    List<Product> findExactActiveBySkuOrTranslationName(@Param("reference") String reference);

    @Query("SELECT p FROM Product p WHERE " +
           "(:search IS NULL OR :search = '' OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :search, '%'))) AND " +
           "(:categoryId IS NULL OR p.category.id = :categoryId) AND " +
           "(:manufacturerId IS NULL OR p.manufacturer.id = :manufacturerId)")
    Page<Product> searchAndFilterProducts(
            @Param("search") String search,
            @Param("categoryId") Long categoryId,
            @Param("manufacturerId") Long manufacturerId,
            Pageable pageable);

       @Query("SELECT DISTINCT p FROM Product p LEFT JOIN p.translations t WHERE " +
              "(:keyword IS NULL OR :keyword = '' OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(t.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) AND " +
              "(:categoryId IS NULL OR p.category.id = :categoryId) AND " +
              "(:manufacturerId IS NULL OR p.manufacturer.id = :manufacturerId)")
       Page<Product> searchProductsAdmin(
              @Param("keyword") String keyword, 
              @Param("categoryId") Long categoryId, 
              @Param("manufacturerId") Long manufacturerId, 
              Pageable pageable);

}
