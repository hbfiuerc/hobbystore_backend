package com.tungnx.hobbystore.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.ProductTranslationKey;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.entity.Wishlist;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.repository.WishlistRepository;

@SpringBootTest
@ActiveProfiles("test")
class WishlistServiceTest {

    @Autowired private ProductService productService;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private WishlistRepository wishlistRepository;

    @Test
    void wishlistProductsAreReturnedAsSerializableProductData() {
        User user = new User();
        user.setUsername("wishlist-test-user");
        user.setEmail("wishlist-test@example.com");
        user.setPassword("test");
        user = userRepository.saveAndFlush(user);

        Product product = new Product();
        product.setSku("WISHLIST-TEST-PRODUCT");
        product.setPriceJpy(BigDecimal.TEN);
        product.setPriceVnd(BigDecimal.valueOf(2_000));
        product.setStockQuantity(1);
        product = productRepository.saveAndFlush(product);

        ProductTranslation translation = new ProductTranslation();
        translation.setId(new ProductTranslationKey(product.getId(), "vi"));
        translation.setProduct(product);
        translation.setName("Sản phẩm yêu thích kiểm thử");
        product.getTranslations().add(translation);
        productRepository.saveAndFlush(product);

        Wishlist wishlist = new Wishlist();
        wishlist.setUserId(user.getId());
        wishlist.setProductId(product.getId());
        wishlistRepository.saveAndFlush(wishlist);

        var products = productService.getWishlistProducts(user.getId(), "vi");

        assertThat(products).hasSize(1);
        Map<String, Object> result = products.getFirst();
        assertThat(result.get("id")).isEqualTo(product.getId());
        assertThat(result.get("name")).isEqualTo("Sản phẩm yêu thích kiểm thử");

        wishlistRepository.delete(wishlist);
        productRepository.deleteById(product.getId());
        userRepository.deleteById(user.getId());
    }
}
