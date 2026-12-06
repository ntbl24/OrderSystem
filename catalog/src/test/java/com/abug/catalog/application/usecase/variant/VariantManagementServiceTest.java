package com.abug.catalog.application.usecase.variant;

import com.abug.catalog.application.command.VariantCommand;
import com.abug.catalog.application.port.out.CatalogEventPort;
import com.abug.catalog.application.port.out.OptionStore;
import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.Price;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.domain.model.Variant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VariantManagementServiceTest {
    @Mock private ProductStore products;
    @Mock private VariantStore variants;
    @Mock private OptionStore options;
    @Mock private CatalogEventPort events;
    private VariantManagementService service;

    @BeforeEach
    void setUp() {
        service = new VariantManagementService(products, variants, options, events);
    }

    @Test
    void create_whenMissingValueForProductOption_rejectsVariant() {
        ProductId productId = ProductId.of(UUID.randomUUID());
        OptionId optionId = OptionId.of(UUID.randomUUID());
        ProductOption option = ProductOption.reconstitute(optionId, 0L, productId, "Size", 0, List.of());
        option.addValue("M", 0);
        when(products.lockById(productId)).thenReturn(Optional.of(Product.reconstitute(productId, 0L,
                "Shirt", Handle.of("shirt"), null, null, null, null, ProductStatus.DRAFT, null, null, null)));
        when(variants.findBySku(Sku.of("TS-M"))).thenReturn(Optional.empty());
        when(options.findByProductId(productId)).thenReturn(List.of(option));
        var command = new VariantCommand("TS-M", null, "M", new BigDecimal("10.00"),
                null, null, null, 0, Set.of());

        assertThatThrownBy(() -> service.create(productId, command))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Variant must have one value for each product option");
    }

    @Test
    void archive_lastActiveVariantOfPublishedProduct_rejects() {
        ProductId productId = ProductId.of(UUID.randomUUID());
        VariantId variantId = VariantId.of(UUID.randomUUID());
        Product published = Product.reconstitute(productId, 0L, "Shirt", Handle.of("shirt"), null, null, null, null,
                ProductStatus.PUBLISHED, null, null, null);
        Variant active = Variant.reconstitute(variantId, 0L, productId, Sku.of("TS-M"), null, "M",
                Price.of(BigDecimal.TEN), true, null, null, null, 0, Set.of());
        when(variants.findById(variantId)).thenReturn(Optional.of(active));
        when(products.lockById(productId)).thenReturn(Optional.of(published));
        when(variants.countActiveByProductId(productId)).thenReturn(1L);

        assertThatThrownBy(() -> service.archive(variantId))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("last active variant");
    }
}
