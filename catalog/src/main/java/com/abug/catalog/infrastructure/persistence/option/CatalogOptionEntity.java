package com.abug.catalog.infrastructure.persistence.option;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.abug.catalog.domain.model.OptionValue;
import com.abug.catalog.domain.model.ProductOption;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "catalog_options")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CatalogOptionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Version
    private Long version;
    @Column(name = "product_id", nullable = false)
    private UUID productId;
    @Column(nullable = false)
    private String name;
    @Column(name = "display_position", nullable = false)
    private int position;
    @OneToMany(mappedBy = "option", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OptionValueEntity> values = new ArrayList<>();

    void apply(ProductOption option) {
        productId = option.getProductId().value();
        name = option.getName();
        position = option.getPosition();

        Map<UUID, OptionValueEntity> existing = new HashMap<>();
        for (OptionValueEntity value : values) existing.put(value.getId(), value);
        Set<UUID> desiredIds = option.getValues().stream()
                .map(value -> value.id().value())
                .collect(java.util.stream.Collectors.toSet());
        for (Iterator<OptionValueEntity> iterator = values.iterator(); iterator.hasNext();) {
            OptionValueEntity value = iterator.next();
            if (!desiredIds.contains(value.getId())) {
                iterator.remove();
            }
        }

        for (OptionValue value : option.getValues()) {
            OptionValueEntity entity = existing.get(value.id().value());
            if (entity == null) {
                entity = new OptionValueEntity(this);
                values.add(entity);
            }
            entity.apply(value);
        }
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public String getName() { return name; }
    public int getPosition() { return position; }
    public List<OptionValueEntity> getValues() { return values; }
}
