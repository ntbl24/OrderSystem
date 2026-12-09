package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentAddressEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FulfillmentAddressJpaRepository extends JpaRepository<FulfillmentAddressEntity, UUID> {
}

