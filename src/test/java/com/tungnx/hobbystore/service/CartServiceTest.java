package com.tungnx.hobbystore.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.tungnx.hobbystore.entity.Cart;
import com.tungnx.hobbystore.entity.CartItem;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.ProductTranslationKey;
import com.tungnx.hobbystore.repository.CartItemRepository;
import com.tungnx.hobbystore.repository.CartRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.UserRepository;

class CartServiceTest {
    @Test
    void usesRequestedProductTranslationAndFallsBackToVietnamese() {
        CartRepository repository = mock(CartRepository.class);
        CartService service = new CartService(repository, mock(CartItemRepository.class),
                mock(ProductRepository.class), mock(UserRepository.class));
        Product product = new Product();
        product.setId(10L);
        product.getTranslations().add(translation("vi", "Mô hình Gundam"));
        product.getTranslations().add(translation("ja", "ガンダムの模型"));
        CartItem item = new CartItem();
        item.setProduct(product);
        item.setQuantity(1);
        Cart cart = new Cart();
        cart.getCartItems().add(item);
        when(repository.findByUserId(1L)).thenReturn(Optional.of(cart));

        assertEquals("ガンダムの模型", service.getCartItems(1L, "ja").getFirst().product().name());
        assertEquals("Mô hình Gundam", service.getCartItems(1L, "vi").getFirst().product().name());
        assertEquals("Mô hình Gundam", service.getCartItems(1L, "xx").getFirst().product().name());
    }

    private ProductTranslation translation(String language, String name) {
        ProductTranslation translation = new ProductTranslation();
        translation.setId(new ProductTranslationKey(10L, language));
        translation.setName(name);
        return translation;
    }
}
