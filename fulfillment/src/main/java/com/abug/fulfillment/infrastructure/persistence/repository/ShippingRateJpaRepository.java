package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.ShippingRateEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShippingRateJpaRepository extends JpaRepository<ShippingRateEntity, UUID> {
    List<ShippingRateEntity> findByShippingOptionId(UUID shippingOptionId);
    List<ShippingRateEntity> findByShippingOptionIdAndEnabledTrueAndCountryCode(UUID shippingOptionId, String countryCode);
}

