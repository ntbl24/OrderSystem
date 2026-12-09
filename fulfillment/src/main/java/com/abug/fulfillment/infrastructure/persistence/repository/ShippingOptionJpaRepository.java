package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.ShippingOptionEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShippingOptionJpaRepository extends JpaRepository<ShippingOptionEntity, UUID> {
    Optional<ShippingOptionEntity> findByCode(String code);
    boolean existsByCode(String code);
    List<ShippingOptionEntity> findByEnabledTrue();
}

