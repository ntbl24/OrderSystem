package com.abug.catalog.application.usecase.product;

import com.abug.catalog.application.command.ProductCommand;
import com.abug.catalog.application.port.in.ProductDetail;
import com.abug.catalog.application.port.out.CatalogEventPort;
import com.abug.catalog.application.port.out.OptionStore;
import com.abug.catalog.application.port.out.ProductCategoryStore;
import com.abug.catalog.application.port.out.ProductMediaStore;
import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.Handle;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductManagementServiceTest {
    @Mock private ProductStore products;
    @Mock private VariantStore variants;
    @Mock private OptionStore options;
    @Mock private ProductMediaStore media;
    @Mock private ProductCategoryStore productCategories;
    @Mock private CatalogEventPort events;
    private ProductManagementService service;

    @BeforeEach
    void setUp() {
        service = new ProductManagementService(products, variants, options, media, productCategories, events);
    }

    @Test
    void create_withUniqueHandle_createsDraft() {
        ProductId id = ProductId.of(UUID.randomUUID());
        var command = new ProductCommand("Shirt", "shirt", null, "Description", "Brand");
        when(products.existsByHandle(Handle.of("shirt"))).thenReturn(false);
        when(products.save(any(Product.class))).thenReturn(product(id, ProductStatus.DRAFT));

        Product result = service.create(command);

        assertThat(result.getStatus()).isEqualTo(ProductStatus.DRAFT);
        assertThat(result.getHandle()).isEqualTo(Handle.of("shirt"));
        verify(events).record("catalog.product.created.v1", id.value());
    }

    @Test
    void publish_withoutActiveVariants_rejectsAndDoesNotSave() {
        ProductId id = ProductId.of(UUID.randomUUID());
        when(products.lockById(id)).thenReturn(Optional.of(product(id, ProductStatus.DRAFT)));
        when(variants.countActiveByProductId(id)).thenReturn(0L);

        assertThatThrownBy(() -> service.publish(id))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Product must have an active variant before publishing");
    }

    @Test
    void publish_withActiveVariant_changesDomainStateAndRecordsEvent() {
        ProductId id = ProductId.of(UUID.randomUUID());
        Product product = product(id, ProductStatus.DRAFT);
        when(products.lockById(id)).thenReturn(Optional.of(product));
        when(variants.countActiveByProductId(id)).thenReturn(1L);
        when(products.save(product)).thenReturn(product);

        service.publish(id);

        assertThat(product.getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        verify(events).record("catalog.product.published.v1", id.value());
    }

    @Test
    void getAdminDetail_includesInactiveVariants() {
        ProductId id = ProductId.of(UUID.randomUUID());
        Product product = product(id, ProductStatus.DRAFT);
        Variant archivedVariant = Variant.reconstitute(VariantId.of(UUID.randomUUID()), 0L, id,
                Sku.of("TS-OLD"), null, "Old", Price.of(BigDecimal.TEN), false, null, null, null, 0, Set.of());
        when(products.findById(id)).thenReturn(Optional.of(product));
        when(productCategories.findByProductId(id)).thenReturn(List.of());
        when(variants.findByProductId(id)).thenReturn(List.of(archivedVariant));
        when(options.findByProductId(id)).thenReturn(List.of());
        when(media.findByProductId(id)).thenReturn(List.of());

        ProductDetail detail = service.getAdminDetail(id);

        assertThat(detail.variants()).containsExactly(archivedVariant);
    }

    private static Product product(ProductId id, ProductStatus status) {
        return Product.reconstitute(id, 0L, "Shirt", Handle.of("shirt"), null, null, null, null,
                status, null, null, null);
    }
}
