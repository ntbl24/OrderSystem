package com.abug.catalog.application.usecase.variant;

import com.abug.catalog.application.command.VariantCommand;
import com.abug.catalog.application.port.in.VariantUseCase;
import com.abug.catalog.application.port.out.CatalogEventPort;
import com.abug.catalog.application.port.out.OptionStore;
import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.exception.ConflictException;
import com.abug.catalog.domain.exception.ResourceNotFoundException;
import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.Price;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.domain.valueobject.Weight;
import com.abug.catalog.domain.model.Variant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class VariantManagementService implements VariantUseCase {
    private static final int MAX_BULK_SIZE = 100;
    private final ProductStore products;
    private final VariantStore variants;
    private final OptionStore options;
    private final CatalogEventPort events;

    @Override
    public Variant create(ProductId productId, VariantCommand command) {
        lockProduct(productId);
        Sku sku = Sku.of(command.sku());
        validateSkuAvailable(sku, null);
        Set<OptionValueId> valueIds = command.optionValueIds() == null
                ? Set.of()
                : command.optionValueIds().stream().map(OptionValueId::of).collect(Collectors.toSet());
        List<ProductOption> productOptions = options.findByProductId(productId);
        Variant variant = Variant.create(
                productId,
                sku,
                command.barcode(),
                command.title(),
                Price.of(command.price()),
                Weight.ofNullable(command.weight()),
                command.dimensions(),
                command.material(),
                position(command.position()),
                valueIds,
                productOptions
        );
        validateUniqueCombination(productId, valueIds, null);
        Variant saved = variants.save(variant);
        events.record("catalog.variant.created.v1", saved.getId().value());
        return saved;
    }

    @Override
    public Variant update(VariantId id, VariantCommand command) {
        Variant variant = get(id);
        lockProduct(variant.getProductId());
        Sku sku = Sku.of(command.sku());
        validateSkuAvailable(sku, id);
        Set<OptionValueId> valueIds = command.optionValueIds() == null
                ? variant.getOptionValueIds()
                : command.optionValueIds().stream().map(OptionValueId::of).collect(Collectors.toSet());
        List<ProductOption> productOptions = options.findByProductId(variant.getProductId());
        variant.assignOptionValues(valueIds, productOptions);
        validateUniqueCombination(variant.getProductId(), valueIds, id);
        variant.updateDetails(
                sku,
                command.barcode(),
                command.title(),
                Price.of(command.price()),
                Weight.ofNullable(command.weight()),
                command.dimensions(),
                command.material(),
                position(command.position())
        );
        Variant saved = variants.save(variant);
        events.record("catalog.variant.updated.v1", saved.getId().value());
        return saved;
    }

    @Override
    public void delete(VariantId id) {
        Variant variant = get(id);
        Product product = lockProduct(variant.getProductId());
        ensurePublishedProductRetainsActiveVariant(product, variant);
        variants.delete(id);
        events.record("catalog.variant.deleted.v1", id.value());
    }

    @Override
    public void archive(VariantId id) {
        Variant variant = get(id);
        Product product = lockProduct(variant.getProductId());
        ensurePublishedProductRetainsActiveVariant(product, variant);
        variant.archive();
        variants.save(variant);
        events.record("catalog.variant.archived.v1", id.value());
    }

    @Override
    @Transactional(readOnly = true)
    public Variant get(VariantId id) {
        return variants.findById(id).orElseThrow(() -> new ResourceNotFoundException("Variant not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public Variant getBySku(Sku sku) {
        return variants.findBySku(sku).orElseThrow(() -> new ResourceNotFoundException("Variant not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Variant> listByProduct(ProductId productId) {
        if (!products.existsById(productId)) {
            throw new ResourceNotFoundException("Product not found");
        }
        return variants.findByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Variant> getBulk(List<VariantId> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        if (ids.size() > MAX_BULK_SIZE) {
            throw new BusinessRuleViolationException("At most 100 variant IDs may be requested");
        }
        return variants.findAllById(ids.stream().distinct().toList());
    }

    private Product lockProduct(ProductId id) {
        return products.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private void ensurePublishedProductRetainsActiveVariant(Product product, Variant target) {
        if (product.isPublished() && target.isActive()
                && variants.countActiveByProductId(product.getId()) <= 1) {
            throw new BusinessRuleViolationException(
                    "Cannot remove the last active variant of a published product; unpublish first");
        }
    }

    private void validateSkuAvailable(Sku sku, VariantId currentId) {
        variants.findBySku(sku).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new ConflictException("SKU already exists");
            }
        });
    }

    private void validateUniqueCombination(ProductId productId, Set<OptionValueId> valueIds, VariantId currentId) {
        boolean duplicate = variants.findByProductId(productId).stream()
                .anyMatch(existing -> !existing.getId().equals(currentId)
                        && existing.getOptionValueIds().equals(new HashSet<>(valueIds)));
        if (duplicate) {
            throw new ConflictException("Variant option combination already exists");
        }
    }

    private static int position(Integer position) {
        return position == null ? 0 : position;
    }
}
