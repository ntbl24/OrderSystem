package com.abug.inventory.infrastructure.persistence.jpa;

import com.abug.inventory.infrastructure.persistence.entity.StockLocationEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockLocationJpaRepository extends JpaRepository<StockLocationEntity, UUID> {
    Optional<StockLocationEntity> findFirstByIsDefaultTrue();
    List<StockLocationEntity> findAllByIsActiveTrue();
    boolean existsByNameIgnoreCase(String name);
}

