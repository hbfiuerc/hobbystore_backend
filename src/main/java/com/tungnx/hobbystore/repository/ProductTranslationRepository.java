package com.tungnx.hobbystore.repository;

import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.ProductTranslationKey;

public interface ProductTranslationRepository extends JpaRepository<ProductTranslation, ProductTranslationKey> {

    @Query("""
            select t.id.productId as productId, t.name as name
            from ProductTranslation t
            where t.id.productId in :productIds and t.id.languageCode = :language
            """)
    List<LocalizedName> findNames(@Param("productIds") Set<Long> productIds, @Param("language") String language);

    interface LocalizedName {
        Long getProductId();
        String getName();
    }
}
