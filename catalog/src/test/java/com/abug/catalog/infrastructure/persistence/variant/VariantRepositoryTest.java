package com.abug.catalog.infrastructure.persistence.variant;

import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.model.OptionValue;
import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.Price;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.model.Variant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class VariantRepositoryTest {
    @Autowired private ProductStore products;
    @Autowired private VariantStore variants;
    @Autowired private VariantRepository repository;

    @Test
    void save_whenOptionCombinationAlreadyExists_shouldBeRejectedByDatabase() {
        ProductId productId = products.save(
                Product.create("Shirt", Handle.of("shirt-unique-combination"), null, null, null)).getId();
        OptionValueId sizeValue = OptionValueId.of(UUID.randomUUID());
        OptionValueId colorValue = OptionValueId.of(UUID.randomUUID());
        ProductOption size = ProductOption.reconstitute(OptionId.of(UUID.randomUUID()), 0L, productId, "Size", 0,
                List.of(new OptionValue(sizeValue, "M", 0)));
        ProductOption color = ProductOption.reconstitute(OptionId.of(UUID.randomUUID()), 0L, productId, "Color", 1,
                List.of(new OptionValue(colorValue, "Blue", 0)));
        variants.save(variant(productId, "SHIRT-BLUE-M", Set.of(sizeValue, colorValue), List.of(size, color)));
        repository.flush();
        Variant duplicate = variant(productId, "SHIRT-M-BLUE", Set.of(colorValue, sizeValue), List.of(size, color));

        assertThatThrownBy(() -> {
            variants.save(duplicate);
            repository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Variant variant(ProductId productId, String sku, Set<OptionValueId> valueIds,
                                   List<ProductOption> options) {
        return Variant.create(productId, Sku.of(sku), null, null, Price.of(new BigDecimal("20.00")),
                null, null, null, 0, valueIds, options);
    }
}
