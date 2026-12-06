package com.abug.inventory.infrastructure.persistence.adapter;

import com.abug.inventory.application.port.out.StockLocationRepository;
import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.infrastructure.persistence.entity.AddressEmbeddable;
import com.abug.inventory.infrastructure.persistence.entity.StockLocationEntity;
import com.abug.inventory.infrastructure.persistence.jpa.StockLocationJpaRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JpaStockLocationAdapter implements StockLocationRepository {
    private final StockLocationJpaRepository jpaRepository;

    @Override
    public StockLocation save(StockLocation location) {
        StockLocationEntity entity = jpaRepository.findById(location.id().value())
                .map(existing -> {
                    existing.updateFrom(
                            location.name(),
                            AddressEmbeddable.from(location.address()),
                            location.isDefault(),
                            location.isActive(),
                            location.updatedAt()
                    );
                    return existing;
                })
                .orElseGet(() -> new StockLocationEntity(
                        location.id().value(),
                        location.name(),
                        AddressEmbeddable.from(location.address()),
                        location.isDefault(),
                        location.isActive(),
                        location.version(),
                        location.createdAt(),
                        location.updatedAt()
                ));
        return toDomain(jpaRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<StockLocation> findById(StockLocationId id) {
        return jpaRepository.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<StockLocation> findDefault() {
        return jpaRepository.findFirstByIsDefaultTrue().map(this::toDomain);
    }

    @Override
    public List<StockLocation> findAll(boolean activeOnly) {
        List<StockLocationEntity> entities = activeOnly
                ? jpaRepository.findAllByIsActiveTrue()
                : jpaRepository.findAll();
        return entities.stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByNameIgnoreCase(String name) {
        return jpaRepository.existsByNameIgnoreCase(name);
    }

    @Override
    public void deleteById(StockLocationId id) {
        jpaRepository.deleteById(id.value());
    }

    private StockLocation toDomain(StockLocationEntity e) {
        return StockLocation.reconstitute(
                new StockLocationId(e.getId()),
                e.getName(),
                e.getAddress() != null ? e.getAddress().toDomain() : null,
                e.isDefault(),
                e.isActive(),
                e.getVersion(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}

