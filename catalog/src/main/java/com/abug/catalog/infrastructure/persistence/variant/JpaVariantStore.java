package com.abug.catalog.infrastructure.persistence.variant;

import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.domain.model.Variant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional
class JpaVariantStore implements VariantStore {
    private final VariantRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Optional<Variant> findById(VariantId id) {
        return repository.findById(id.value()).map(VariantPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Variant> findBySku(Sku sku) {
        return repository.findBySku(sku.value()).map(VariantPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Variant> findByProductId(ProductId productId) {
        return repository.findByProductIdOrderByPositionAsc(productId.value()).stream()
                .map(VariantPersistenceMapper::domain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Variant> findAllById(Collection<VariantId> ids) {
        return repository.findAllById(ids.stream().map(VariantId::value).toList()).stream()
                .map(VariantPersistenceMapper::domain).toList();
    }

    @Override
    public Variant save(Variant variant) {
        VariantEntity entity;
        if (variant.getId() == null) {
            entity = new VariantEntity();
        } else {
            entity = repository.findById(variant.getId().value()).orElseThrow();
            if (!Objects.equals(variant.getVersion(), entity.getVersion())) {
                throw new ObjectOptimisticLockingFailureException(VariantEntity.class, variant.getId().value());
            }
        }
        VariantPersistenceMapper.update(variant, entity);
        return VariantPersistenceMapper.domain(repository.save(entity));
    }

    @Override
    public void delete(VariantId id) {
        repository.delete(repository.findById(id.value()).orElseThrow());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsBySku(Sku sku) {
        return repository.existsBySku(sku.value());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByProductId(ProductId productId) {
        return repository.existsByProductId(productId.value());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByOptionValueId(OptionValueId optionValueId) {
        return repository.existsByOptionValueIdsContains(optionValueId.value());
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveByProductId(ProductId productId) {
        return repository.countByProductIdAndActiveTrue(productId.value());
    }
}
