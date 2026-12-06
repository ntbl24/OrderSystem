package com.abug.catalog.infrastructure.persistence.option;

import com.abug.catalog.application.port.out.OptionStore;
import com.abug.catalog.domain.model.OptionValue;
import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional
class JpaOptionStore implements OptionStore {
    private final CatalogOptionRepository options;
    private final OptionValueRepository values;

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductOption> findById(OptionId id) {
        return options.findById(id.value()).map(OptionPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductOption> findByValueId(OptionValueId valueId) {
        return values.findWithOptionById(valueId.value())
                .map(OptionValueEntity::getOption)
                .map(OptionPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductOption> findByProductId(ProductId productId) {
        return options.findByProductIdOrderByPositionAsc(productId.value()).stream()
                .map(OptionPersistenceMapper::domain).toList();
    }

    @Override
    public ProductOption save(ProductOption option) {
        CatalogOptionEntity entity;
        if (option.getId() == null) {
            entity = new CatalogOptionEntity();
        } else {
            entity = options.findById(option.getId().value()).orElseThrow();
            if (!Objects.equals(option.getVersion(), entity.getVersion())) {
                throw new ObjectOptimisticLockingFailureException(CatalogOptionEntity.class, option.getId().value());
            }
        }
        Set<UUID> desiredValueIds = option.getValues().stream()
                .map(OptionValue::id)
                .map(OptionValueId::value)
                .collect(Collectors.toSet());
        List<OptionValueEntity> removedValues = entity.getValues().stream()
                .filter(value -> !desiredValueIds.contains(value.getId()))
                .toList();
        values.deleteAll(removedValues);
        OptionPersistenceMapper.update(option, entity);
        return OptionPersistenceMapper.domain(options.save(entity));
    }

    @Override
    public void delete(OptionId id) {
        options.delete(options.findById(id.value()).orElseThrow());
    }
}
