package com.abug.fulfillment.infrastructure.worker;

import com.abug.fulfillment.application.port.out.provider.FulfillmentProvider;
import com.abug.fulfillment.application.usecase.FulfillmentLifecycleService;
import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.domain.model.FulfillmentStatus;
import com.abug.fulfillment.domain.model.InventorySyncStatus;
import com.abug.fulfillment.infrastructure.configuration.FulfillmentProperties;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentOrderEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentShipmentEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentOrderJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentShipmentJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.OutboxEventJpaRepository;
import com.abug.fulfillment.infrastructure.provider.FulfillmentProviderRegistry;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "fulfillment.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class ReconciliationWorker {

    private final FulfillmentShipmentJpaRepository shipmentRepository;
    private final FulfillmentOrderJpaRepository fulfillmentOrderRepository;
    private final OutboxEventJpaRepository outboxRepository;
    private final FulfillmentLifecycleService lifecycleService;
    private final FulfillmentProviderRegistry providerRegistry;
    private final FulfillmentProperties properties;
    private final TransactionTemplate transactionTemplate;

    @Scheduled(fixedDelayString = "${fulfillment.scheduling.reconciliation-poll-ms:30000}")
    public void reconcile() {
        retryPendingInventoryConsumes();
        reconcileStuckCreatingShipments();
        checkOpenOrderSlaAndOutboxHealth();
    }

    public void retryPendingInventoryConsumes() {
        List<FulfillmentShipmentEntity> pending = shipmentRepository.findByStatusAndInventorySyncStatusIn(
                FulfillmentStatus.SHIPPED,
                List.of(InventorySyncStatus.PENDING, InventorySyncStatus.FAILED)
        );
        for (FulfillmentShipmentEntity shipment : pending) {
            boolean ok = lifecycleService.syncInventoryConsume(shipment.getId());
            if (!ok) {
                log.warn("Reconciliation retry inventory consume still pending for fulfillmentId={} orderId={}",
                        shipment.getId(), shipment.getOrderId());
            }
        }
    }

    public void reconcileStuckCreatingShipments() {
        Instant threshold = Instant.now().minusSeconds(properties.getScheduling().getCreatingStuckSeconds());
        List<FulfillmentShipmentEntity> stuck = shipmentRepository.findByStatusAndCreatedAtBefore(
                FulfillmentStatus.CREATING, threshold);
        for (FulfillmentShipmentEntity shipment : stuck) {
            try {
                FulfillmentProvider provider = providerRegistry.getRequired(shipment.getProviderId());
                Optional<FulfillmentProvider.CreateShipmentResult> found =
                        provider.findByReference(shipment.getProviderReference());
                if (found.isPresent() && found.get().success()) {
                    FulfillmentProvider.CreateShipmentResult res = found.get();
                    transactionTemplate.executeWithoutResult(status -> {
                        shipmentRepository.lockById(shipment.getId()).ifPresent(locked -> {
                            if (locked.getStatus() == FulfillmentStatus.CREATING) {
                                locked.setStatus(FulfillmentStatus.PACKED);
                                locked.setPackedAt(Instant.now());
                                locked.setTrackingNumber(res.trackingNumber());
                                locked.setTrackingUrl(res.trackingUrl());
                                locked.setProviderData(res.providerData());
                                shipmentRepository.save(locked);
                            }
                        });
                    });
                } else {
                    log.warn("Stuck CREATING fulfillment requires manual check: fulfillmentId={} ref={}",
                            shipment.getId(), shipment.getProviderReference());
                }
            } catch (Exception ex) {
                log.warn("Error reconciling CREATING fulfillmentId={}: {}", shipment.getId(), ex.getMessage());
            }
        }
    }

    private void checkOpenOrderSlaAndOutboxHealth() {
        Instant slaThreshold = Instant.now().minusSeconds(properties.getScheduling().getOpenSlaHours() * 3600L);
        List<FulfillmentOrderEntity> overdue = fulfillmentOrderRepository.findByStatusAndCreatedAtBefore(
                FulfillmentOrderStatus.OPEN, slaThreshold);
        if (!overdue.isEmpty()) {
            log.warn("Found {} OPEN fulfillment orders exceeding {}h SLA",
                    overdue.size(), properties.getScheduling().getOpenSlaHours());
        }
        long pendingOutbox = outboxRepository.countByPublishedAtIsNullAndQuarantinedFalse();
        long quarantinedOutbox = outboxRepository.countByQuarantinedTrue();
        if (pendingOutbox > 100 || quarantinedOutbox > 0) {
            log.warn("Outbox health alert: pending={} quarantined={}", pendingOutbox, quarantinedOutbox);
        }
    }
}

