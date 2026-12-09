package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentProviderEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FulfillmentProviderJpaRepository extends JpaRepository<FulfillmentProviderEntity, String> {
    List<FulfillmentProviderEntity> findByEnabledTrue();
}

