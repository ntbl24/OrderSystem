package com.abug.catalog.infrastructure.persistence.option;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.Optional;

public interface CatalogOptionRepository extends JpaRepository<CatalogOptionEntity, UUID> {
    @Override
    @EntityGraph(attributePaths = "values")
    Optional<CatalogOptionEntity> findById(UUID id);

    @Override
    @EntityGraph(attributePaths = "values")
    java.util.List<CatalogOptionEntity> findAllById(Iterable<UUID> ids);

    @EntityGraph(attributePaths = "values")
    List<CatalogOptionEntity> findByProductIdOrderByPositionAsc(UUID productId);
}
