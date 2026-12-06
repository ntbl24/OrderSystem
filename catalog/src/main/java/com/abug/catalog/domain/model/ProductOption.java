package com.abug.catalog.domain.model;

import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.exception.ConflictException;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ProductOption {
    private OptionId id;
    private Long version;
    private ProductId productId;
    private String name;
    private int position;
    private final List<OptionValue> values = new ArrayList<>();

    private ProductOption() {}

    public static ProductOption create(ProductId productId, String name, int position) {
        ProductOption option = new ProductOption();
        option.productId = Objects.requireNonNull(productId, "ProductId is required");
        option.update(name, position);
        return option;
    }

    public static ProductOption reconstitute(OptionId id, Long version, ProductId productId, String name,
                                             int position, List<OptionValue> values) {
        ProductOption option = new ProductOption();
        option.id = id;
        option.version = version;
        option.productId = productId;
        option.name = name;
        option.position = position;
        option.values.addAll(values);
        return option;
    }

    public void update(String name, int position) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleViolationException("Option name is required");
        }
        this.name = name.trim();
        this.position = position;
    }

    public OptionValue addValue(String value, int position) {
        OptionValue candidate = OptionValue.create(value, position);
        boolean duplicate = values.stream()
                .anyMatch(existing -> existing.value().equalsIgnoreCase(candidate.value()));
        if (duplicate) {
            throw new ConflictException("Option value already exists in this option");
        }
        values.add(candidate);
        return candidate;
    }

    public void updateValue(OptionValueId valueId, String value, int position) {
        int index = indexOf(valueId);
        OptionValue updated = new OptionValue(valueId, value, position);
        boolean duplicate = values.stream()
                .anyMatch(existing -> !existing.id().equals(valueId)
                        && existing.value().equalsIgnoreCase(updated.value()));
        if (duplicate) {
            throw new ConflictException("Option value already exists in this option");
        }
        values.set(index, updated);
    }

    public void removeValue(OptionValueId valueId) {
        values.remove(indexOf(valueId));
    }

    private int indexOf(OptionValueId valueId) {
        for (int i = 0; i < values.size(); i++) {
            if (valueId.equals(values.get(i).id())) {
                return i;
            }
        }
        throw new BusinessRuleViolationException("Option value does not belong to this option");
    }

    public OptionId getId() { return id; }
    public Long getVersion() { return version; }
    public ProductId getProductId() { return productId; }
    public String getName() { return name; }
    public int getPosition() { return position; }
    public List<OptionValue> getValues() { return List.copyOf(values); }
}
