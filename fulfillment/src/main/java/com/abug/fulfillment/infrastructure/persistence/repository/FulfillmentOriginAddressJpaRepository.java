package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOriginAddressEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FulfillmentOriginAddressJpaRepository extends JpaRepository<FulfillmentOriginAddressEntity, UUID> {
}

