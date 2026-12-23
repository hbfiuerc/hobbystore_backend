package com.tungnx.hobbystore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tungnx.hobbystore.entity.Category;
import com.tungnx.hobbystore.entity.Manufacturer;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.entity.ProductTranslation;
import com.tungnx.hobbystore.entity.ProductTranslationKey;
import com.tungnx.hobbystore.entity.Series;
import com.tungnx.hobbystore.repository.CategoryRepository;
import com.tungnx.hobbystore.repository.ManufacturerRepository;
import com.tungnx.hobbystore.repository.ProductRepository;
import com.tungnx.hobbystore.repository.SeriesRepository;

@SpringBootTest
@ActiveProfiles("test")
class AdminProductServiceTest {

    @Autowired
    private AdminProductService adminProductService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ManufacturerRepository manufacturerRepository;

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void adminProductPageCanBeSerializedWithRelatedEntities() {
        Category category = new Category();
        category.setSlug("test-category");
        category = categoryRepository.save(category);

        Manufacturer manufacturer = new Manufacturer();
        manufacturer.setName("Test manufacturer");
        manufacturer = manufacturerRepository.save(manufacturer);

        Series series = new Series();
        series.setSlug("test-series");
        series = seriesRepository.save(series);

        Product product = new Product();
        product.setSku("ADMIN-PRODUCT-TEST");
        product.setPriceJpy(BigDecimal.TEN);
        product.setPriceVnd(BigDecimal.valueOf(2_000));
        product.setStockQuantity(1);
        product.setCategory(category);
        product.setManufacturer(manufacturer);
        product.setSeries(series);
        product = productRepository.saveAndFlush(product);

        ProductTranslation translation = new ProductTranslation();
        translation.setId(new ProductTranslationKey(product.getId(), "vi"));
        translation.setProduct(product);
        translation.setName("Sản phẩm kiểm thử");
        product.getTranslations().add(translation);
        productRepository.saveAndFlush(product);

        Page<Map<String, Object>> result = adminProductService
                .getProductsForAdminWithPagination(0, 10, "ADMIN-PRODUCT-TEST", null, null);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().getFirst().get("category"))
                .isInstanceOf(Map.class);
        assertThatCode(() -> objectMapper.writeValueAsString(result))
                .doesNotThrowAnyException();

        productRepository.deleteById(product.getId());
        categoryRepository.deleteById(category.getId());
        manufacturerRepository.deleteById(manufacturer.getId());
        seriesRepository.deleteById(series.getId());
    }
}
