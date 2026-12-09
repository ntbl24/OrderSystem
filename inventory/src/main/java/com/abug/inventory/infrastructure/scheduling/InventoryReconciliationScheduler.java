package com.abug.inventory.infrastructure.scheduling;

import com.abug.inventory.application.usecase.InventoryReconciliationService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        name = "inventory.scheduling.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class InventoryReconciliationScheduler {
    private static final Logger log = LoggerFactory.getLogger(InventoryReconciliationScheduler.class);
    private final InventoryReconciliationService reconciliationService;

    @Scheduled(fixedDelayString = "${inventory.reconciliation.poll-interval:300000}")
    public void reconcile() {
        List<InventoryReconciliationService.ReconciliationMismatch> mismatches = reconciliationService.reconcileAll();
        if (!mismatches.isEmpty()) {
            log.warn("Inventory reconciliation detected {} mismatches", mismatches.size());
        }
    }
}

