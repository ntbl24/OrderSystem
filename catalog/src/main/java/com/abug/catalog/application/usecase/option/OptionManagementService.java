package com.abug.catalog.application.usecase.option;

import com.abug.catalog.application.command.OptionCommand;
import com.abug.catalog.application.command.OptionValueCommand;
import com.abug.catalog.application.port.in.OptionUseCase;
import com.abug.catalog.application.port.out.CatalogEventPort;
import com.abug.catalog.application.port.out.OptionStore;
import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.exception.ConflictException;
import com.abug.catalog.domain.exception.ResourceNotFoundException;
import com.abug.catalog.domain.model.OptionValue;
import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class OptionManagementService implements OptionUseCase {
    private final ProductStore products;
    private final OptionStore options;
    private final VariantStore variants;
    private final CatalogEventPort events;

    @Override
    public ProductOption create(ProductId productId, OptionCommand command) {
        lockProduct(productId);
        if (variants.existsByProductId(productId)) {
            throw new ConflictException(
                    "Options cannot be added after variants exist; remove variants before adding options");
        }
        ProductOption candidate = ProductOption.create(productId, command.name(), position(command.position()));
        ensureUniqueOptionName(productId, candidate.getName(), null);
        ProductOption created = options.save(candidate);
        events.record("catalog.option.created.v1", productId.value());
        return created;
    }

    @Override
    public ProductOption update(OptionId id, OptionCommand command) {
        ProductOption option = get(id);
        lockProduct(option.getProductId());
        option.update(command.name(), position(command.position()));
        ensureUniqueOptionName(option.getProductId(), option.getName(), id);
        ProductOption saved = options.save(option);
        events.record("catalog.option.updated.v1", saved.getProductId().value());
        return saved;
    }

    @Override
    public void delete(OptionId id) {
        ProductOption option = get(id);
        lockProduct(option.getProductId());
        if (option.getValues().stream().anyMatch(value -> variants.existsByOptionValueId(value.id()))) {
            throw new ConflictException("Option has values used by variants");
        }
        options.delete(id);
        events.record("catalog.option.deleted.v1", option.getProductId().value());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductOption> list(ProductId productId) {
        if (!products.existsById(productId)) {
            throw new ResourceNotFoundException("Product not found");
        }
        return options.findByProductId(productId);
    }

    @Override
    public OptionValue addValue(OptionId optionId, OptionValueCommand command) {
        ProductOption option = get(optionId);
        lockProduct(option.getProductId());
        OptionValue added = option.addValue(command.value(), position(command.position()));
        ProductOption saved = options.save(option);
        events.record("catalog.option-value.created.v1", option.getProductId().value());
        return findValue(saved, added.id());
    }

    @Override
    public OptionValue updateValue(OptionValueId id, OptionValueCommand command) {
        ProductOption option = options.findByValueId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Option value not found"));
        lockProduct(option.getProductId());
        option.updateValue(id, command.value(), position(command.position()));
        ProductOption saved = options.save(option);
        events.record("catalog.option-value.updated.v1", option.getProductId().value());
        return findValue(saved, id);
    }

    @Override
    public void removeValue(OptionValueId id) {
        ProductOption option = options.findByValueId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Option value not found"));
        lockProduct(option.getProductId());
        if (variants.existsByOptionValueId(id)) {
            throw new ConflictException("Option value is used by a variant");
        }
        option.removeValue(id);
        options.save(option);
        events.record("catalog.option-value.deleted.v1", option.getProductId().value());
    }

    private ProductOption get(OptionId id) {
        return options.findById(id).orElseThrow(() -> new ResourceNotFoundException("Option not found"));
    }

    private void lockProduct(ProductId id) {
        products.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private void ensureUniqueOptionName(ProductId productId, String name, OptionId currentId) {
        boolean duplicate = options.findByProductId(productId).stream()
                .anyMatch(existing -> !existing.getId().equals(currentId)
                        && existing.getName().equalsIgnoreCase(name));
        if (duplicate) {
            throw new ConflictException("Option name already exists for this product");
        }
    }

    private static OptionValue findValue(ProductOption option, OptionValueId id) {
        return option.getValues().stream().filter(value -> value.id().equals(id)).findFirst().orElseThrow();
    }

    private static int position(Integer position) {
        return position == null ? 0 : position;
    }
}
