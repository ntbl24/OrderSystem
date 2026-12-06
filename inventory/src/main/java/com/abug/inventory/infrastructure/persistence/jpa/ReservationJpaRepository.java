package com.abug.inventory.infrastructure.persistence.jpa;

import com.abug.inventory.domain.valueobject.ReservationStatus;
import com.abug.inventory.infrastructure.persistence.entity.ReservationEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationJpaRepository extends JpaRepository<ReservationEntity, UUID> {
    List<ReservationEntity> findByReferenceId(String referenceId);
    List<ReservationEntity> findByReferenceIdAndStatusIn(String referenceId, Collection<ReservationStatus> statuses);
    List<ReservationEntity> findByInventoryItemIdAndLocationId(UUID inventoryItemId, UUID locationId);
    List<ReservationEntity> findByStatusInAndExpiresAtIsNotNullAndExpiresAtLessThanEqual(
            Collection<ReservationStatus> statuses, Instant now);
    List<ReservationEntity> findByStatus(ReservationStatus status);
    List<ReservationEntity> findByStatusIn(Collection<ReservationStatus> statuses);
}

