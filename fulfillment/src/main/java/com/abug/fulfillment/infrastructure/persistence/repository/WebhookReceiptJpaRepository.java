package com.abug.fulfillment.infrastructure.persistence.repository;

import com.abug.fulfillment.infrastructure.persistence.entity.WebhookReceiptEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookReceiptJpaRepository extends JpaRepository<WebhookReceiptEntity, UUID> {
    Optional<WebhookReceiptEntity> findByProviderIdAndProviderEventId(String providerId, String providerEventId);
}

