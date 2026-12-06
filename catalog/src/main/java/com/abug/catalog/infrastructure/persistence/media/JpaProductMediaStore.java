package com.abug.catalog.infrastructure.persistence.media;

import com.abug.catalog.application.port.out.ProductMediaStore;
import com.abug.catalog.domain.model.ProductMedia;
import com.abug.catalog.domain.valueobject.MediaId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional
class JpaProductMediaStore implements ProductMediaStore {
    private final ProductMediaRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductMedia> findById(MediaId id) {
        return repository.findById(id.value()).map(ProductMediaPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductMedia> findByProductId(ProductId productId) {
        return repository.findByProductIdOrderByPositionAsc(productId.value()).stream()
                .map(ProductMediaPersistenceMapper::domain).toList();
    }

    @Override
    public ProductMedia save(ProductMedia media) {
        ProductMediaEntity entity;
        if (media.getId() == null) {
            entity = new ProductMediaEntity();
        } else {
            entity = repository.findById(media.getId().value()).orElseThrow();
            if (!Objects.equals(media.getVersion(), entity.getVersion())) {
                throw new ObjectOptimisticLockingFailureException(ProductMediaEntity.class, media.getId().value());
            }
        }
        ProductMediaPersistenceMapper.update(media, entity);
        return ProductMediaPersistenceMapper.domain(repository.save(entity));
    }

    @Override
    public List<ProductMedia> saveAll(List<ProductMedia> media) {
        Map<UUID, ProductMediaEntity> existing = repository.findAllById(
                        media.stream().map(ProductMedia::getId).map(MediaId::value).toList())
                .stream().collect(Collectors.toMap(ProductMediaEntity::getId, Function.identity()));
        List<ProductMediaEntity> entities = media.stream().map(value -> {
            ProductMediaEntity entity = existing.get(value.getId().value());
            if (entity == null) {
                throw new IllegalArgumentException("Product media does not exist");
            }
            if (!Objects.equals(value.getVersion(), entity.getVersion())) {
                throw new ObjectOptimisticLockingFailureException(ProductMediaEntity.class, value.getId().value());
            }
            ProductMediaPersistenceMapper.update(value, entity);
            return entity;
        }).toList();
        return repository.saveAll(entities).stream().map(ProductMediaPersistenceMapper::domain).toList();
    }

    @Override
    public void delete(MediaId id) {
        repository.delete(repository.findById(id.value()).orElseThrow());
    }
}
