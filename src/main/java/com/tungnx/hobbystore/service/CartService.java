package com.tungnx.hobbystore.service;

import java.util.Optional;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.dto.CartItemRequest;
import com.tungnx.hobbystore.dto.CartItemResponse;
import com.tungnx.hobbystore.dto.CartItemResponse.ImageResponse;
import com.tungnx.hobbystore.dto.CartItemResponse.ProductResponse;
import com.tungnx.hobbystore.entity.Cart;
import com.tungnx.hobbystore.entity.CartItem;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.CartItemRepository;
import com.tungnx.hobbystore.repository.CartRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.UserRepository;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Cart getCartByUser(Long userId) {
        return cartRepository.findByUserId(userId).orElseGet(() -> createCart(userId));
    }

    @Transactional(readOnly = true)
    public List<CartItemResponse> getCartItems(Long userId, String language) {
        return cartRepository.findByUserId(userId)
                .map(cart -> cart.getCartItems().stream().map(item -> toResponse(item, language)).toList())
                .orElse(List.of());
    }

    @Transactional
    public void addToCart(Long userId, CartItemRequest request) {
        Cart cart = getCartByUser(userId);
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm"));
        if (Boolean.TRUE.equals(product.getIsDeleted())) {
            throw new BadRequestException("Sản phẩm đã ngừng bán");
        }

        Optional<CartItem> existingItem =
                cartItemRepository.findByCartIdAndProductId(cart.getId(), product.getId());
        int newQuantity = request.getQuantity();
        if (existingItem.isPresent()) {
            try {
                newQuantity = Math.addExact(existingItem.get().getQuantity(), request.getQuantity());
            } catch (ArithmeticException ex) {
                throw new BadRequestException("Số lượng vượt quá giới hạn");
            }
        }
        if (product.getStockQuantity() == null || newQuantity > product.getStockQuantity()) {
            throw new BadRequestException("Số lượng vượt quá tồn kho hiện có");
        }

        CartItem item = existingItem.orElseGet(CartItem::new);
        item.setCart(cart);
        item.setProduct(product);
        item.setQuantity(newQuantity);
        cartItemRepository.save(item);
        cart.markUpdated();
        cartRepository.save(cart);
    }

    @Transactional
    public void removeCartItem(Long userId, Long cartItemId) {
        CartItem item = cartItemRepository.findByIdAndCartUserId(cartItemId, userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm trong giỏ hàng của bạn"));
        Cart cart = item.getCart();
        cartItemRepository.delete(item);
        cart.markUpdated();
        cartRepository.save(cart);
    }

    private Cart createCart(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy người dùng"));
        Cart cart = new Cart();
        cart.setUser(user);
        cart.setEmailSent(false);
        return cartRepository.save(cart);
    }

    private CartItemResponse toResponse(CartItem item, String language) {
        Product product = item.getProduct();
        String name = nameInLanguage(product, language)
                .or(() -> nameInLanguage(product, "vi"))
                .orElseGet(() -> product.getTranslations().isEmpty()
                        ? product.getSku() : product.getTranslations().get(0).getName());
        List<ImageResponse> images = product.getImages().stream()
                .map(image -> new ImageResponse(
                        image.getImageUrl(), image.getIsThumbnail(), image.getDisplayOrder()))
                .toList();
        ProductResponse productResponse = new ProductResponse(
                product.getId(), product.getSku(), name, product.getPriceVnd(), product.getStockQuantity(),
                product.getStatus() == null ? null : product.getStatus().name(),
                product.getIsPreorder(), product.getDepositAmount(), images);
        return new CartItemResponse(item.getId(), item.getQuantity(), productResponse);
    }

    private Optional<String> nameInLanguage(Product product, String language) {
        return product.getTranslations().stream()
                .filter(translation -> translation.getId().getLanguageCode().equalsIgnoreCase(language))
                .map(ProductTranslation::getName)
                .filter(name -> !name.isBlank())
                .findFirst();
    }
}
