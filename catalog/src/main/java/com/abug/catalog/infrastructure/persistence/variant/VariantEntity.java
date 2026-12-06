package com.abug.catalog.infrastructure.persistence.variant;

import jakarta.persistence.*;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.model.Variant;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "catalog_variants", indexes = {
        @Index(name = "idx_catalog_variant_product", columnList = "product_id"),
        @Index(name = "idx_catalog_variant_sku", columnList = "sku", unique = true)
}, uniqueConstraints = @UniqueConstraint(name = "uk_catalog_variant_combination",
        columnNames = {"product_id", "option_combination_key"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VariantEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Version
    private Long version;
    @Column(name = "product_id", nullable = false)
    private UUID productId;
    @Column(nullable = false)
    private String sku;
    private String barcode;
    private String title;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal price;
    @Column(nullable = false)
    private boolean active;
    private Double weight;
    private String dimensions;
    private String material;
    @Column(name = "display_position")
    private int position;
    @Column(name = "option_combination_key", nullable = false, length = 64)
    private String optionCombinationKey;
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "catalog_variant_option_values", joinColumns = @JoinColumn(name = "variant_id"))
    @Column(name = "option_value_id")
    private Set<UUID> optionValueIds = new LinkedHashSet<>();

    void apply(Variant variant) {
        productId = variant.getProductId().value();
        sku = variant.getSku().value();
        barcode = variant.getBarcode();
        title = variant.getTitle();
        price = variant.getPrice().amount();
        active = variant.isActive();
        weight = variant.getWeight() == null ? null : variant.getWeight().value();
        dimensions = variant.getDimensions();
        material = variant.getMaterial();
        position = variant.getPosition();
        optionValueIds.clear();
        variant.getOptionValueIds().stream().map(OptionValueId::value).forEach(optionValueIds::add);
        updateCombinationKey();
    }

    public UUID getId() { return id; }
    public Long getVersion() { return version; }
    public UUID getProductId() { return productId; }
    public String getSku() { return sku; }
    public String getBarcode() { return barcode; }
    public String getTitle() { return title; }
    public BigDecimal getPrice() { return price; }
    public boolean isActive() { return active; }
    public Double getWeight() { return weight; }
    public String getDimensions() { return dimensions; }
    public String getMaterial() { return material; }
    public int getPosition() { return position; }
    public Set<UUID> getOptionValueIds() { return optionValueIds; }
    public void setOptionValueIds(Set<UUID> valueIds) {
        optionValueIds.clear();
        optionValueIds.addAll(valueIds);
        updateCombinationKey();
    }

    private void updateCombinationKey() {
        String canonical = optionValueIds.stream().map(UUID::toString).sorted().collect(Collectors.joining(","));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            optionCombinationKey = java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
