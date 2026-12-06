package com.abug.catalog.domain.model;

import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.Price;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.domain.valueobject.Weight;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public class Variant {
    private VariantId id;
    private Long version;
    private ProductId productId;
    private Sku sku;
    private String barcode;
    private String title;
    private Price price;
    private boolean active;
    private Weight weight;
    private String dimensions;
    private String material;
    private int position;
    private Set<OptionValueId> optionValueIds;

    private Variant() {}

    public static Variant create(ProductId productId, Sku sku, String barcode, String title, Price price,
                                 Weight weight, String dimensions, String material, int position,
                                 Set<OptionValueId> optionValueIds, List<ProductOption> productOptions) {
        Variant variant = new Variant();
        variant.productId = Objects.requireNonNull(productId, "ProductId is required");
        variant.active = true;
        variant.updateDetails(sku, barcode, title, price, weight, dimensions, material, position);
        variant.assignOptionValues(optionValueIds, productOptions);
        return variant;
    }

    public static Variant reconstitute(VariantId id, Long version, ProductId productId, Sku sku, String barcode,
                                       String title, Price price, boolean active, Weight weight,
                                       String dimensions, String material, int position,
                                       Set<OptionValueId> optionValueIds) {
        Variant variant = new Variant();
        variant.id = id;
        variant.version = version;
        variant.productId = productId;
        variant.sku = sku;
        variant.barcode = barcode;
        variant.title = title;
        variant.price = price;
        variant.active = active;
        variant.weight = weight;
        variant.dimensions = dimensions;
        variant.material = material;
        variant.position = position;
        variant.optionValueIds = Set.copyOf(optionValueIds);
        return variant;
    }

    public void updateDetails(Sku sku, String barcode, String title, Price price, Weight weight,
                              String dimensions, String material, int position) {
        this.sku = Objects.requireNonNull(sku, "SKU is required");
        this.price = Objects.requireNonNull(price, "Price is required");
        this.barcode = barcode;
        this.title = title;
        this.weight = weight;
        this.dimensions = dimensions;
        this.material = material;
        this.position = position;
    }

    public void assignOptionValues(Set<OptionValueId> optionValueIds, List<ProductOption> productOptions) {
        Set<OptionValueId> selectedIds = optionValueIds == null ? Set.of() : Set.copyOf(optionValueIds);
        Map<OptionValueId, OptionId> optionByValueId = productOptions.stream()
                .filter(option -> productId.equals(option.getProductId()))
                .flatMap(option -> option.getValues().stream()
                        .map(value -> Map.entry(value.id(), option.getId())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        if (selectedIds.size() != productOptions.size()) {
            if (productOptions.isEmpty() && selectedIds.isEmpty()) {
                this.optionValueIds = Set.of();
                return;
            }
            throw new BusinessRuleViolationException("Variant must have one value for each product option");
        }
        Set<OptionId> selectedOptions = new HashSet<>();
        for (OptionValueId valueId : selectedIds) {
            OptionId optionId = optionByValueId.get(valueId);
            if (optionId == null || !selectedOptions.add(optionId)) {
                throw new BusinessRuleViolationException(
                        "Variant option values must belong to distinct options of the product");
            }
        }
        this.optionValueIds = selectedIds;
    }

    public void archive() { active = false; }
    public void activate() { active = true; }

    public VariantId getId() { return id; }
    public Long getVersion() { return version; }
    public ProductId getProductId() { return productId; }
    public Sku getSku() { return sku; }
    public String getBarcode() { return barcode; }
    public String getTitle() { return title; }
    public Price getPrice() { return price; }
    public boolean isActive() { return active; }
    public Weight getWeight() { return weight; }
    public String getDimensions() { return dimensions; }
    public String getMaterial() { return material; }
    public int getPosition() { return position; }
    public Set<OptionValueId> getOptionValueIds() { return optionValueIds; }
}
