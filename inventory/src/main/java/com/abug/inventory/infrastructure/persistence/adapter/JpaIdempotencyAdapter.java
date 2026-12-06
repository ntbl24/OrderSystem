package com.abug.inventory.infrastructure.persistence.adapter;

import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.application.port.out.IdempotencyPort;
import com.abug.inventory.domain.exception.ConflictException;
import com.abug.inventory.infrastructure.persistence.entity.InventoryIdempotencyEntity;
import com.abug.inventory.infrastructure.persistence.jpa.InventoryIdempotencyJpaRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JpaIdempotencyAdapter implements IdempotencyPort {
    private final InventoryIdempotencyJpaRepository jpaRepository;
    private final ClockPort clock;

    @Override
    public boolean checkAndRecord(String operation, String referenceId, String payloadHash) {
        Optional<InventoryIdempotencyEntity> existing =
                jpaRepository.findByOperationAndReferenceId(operation, referenceId);
        if (existing.isPresent()) {
            if (!existing.get().getPayloadHash().equals(payloadHash)) {
                throw new ConflictException(
                        "Idempotency conflict for operation " + operation + " and referenceId " + referenceId);
            }
            return true;
        }
        jpaRepository.saveAndFlush(new InventoryIdempotencyEntity(
                UUID.randomUUID(),
                operation,
                referenceId,
                payloadHash,
                clock.now()
        ));
        return false;
    }
}

