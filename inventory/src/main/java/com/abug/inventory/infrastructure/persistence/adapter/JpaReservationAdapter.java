package com.abug.inventory.infrastructure.persistence.adapter;

import com.abug.inventory.application.port.out.ReservationRepository;
import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.ReservationId;
import com.abug.inventory.domain.valueobject.ReservationStatus;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.infrastructure.persistence.entity.ReservationEntity;
import com.abug.inventory.infrastructure.persistence.jpa.ReservationJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JpaReservationAdapter implements ReservationRepository {
    private static final List<ReservationStatus> OPEN_STATUSES =
            List.of(ReservationStatus.ACTIVE, ReservationStatus.PARTIALLY_FULFILLED);

    private final ReservationJpaRepository jpaRepository;
    private final jakarta.persistence.EntityManager entityManager;

    @Override
    public Reservation save(Reservation reservation) {
        ReservationEntity entity = jpaRepository.findById(reservation.id().value())
                .map(existing -> {
                    existing.updateFrom(
                            reservation.quantity(),
                            reservation.fulfilledQuantity(),
                            reservation.description(),
                            reservation.status(),
                            reservation.updatedAt()
                    );
                    return existing;
                })
                .orElseGet(() -> new ReservationEntity(
                        reservation.id().value(),
                        reservation.inventoryItemId().value(),
                        reservation.locationId().value(),
                        reservation.quantity(),
                        reservation.fulfilledQuantity(),
                        reservation.lineItemId(),
                        reservation.referenceId(),
                        reservation.description(),
                        reservation.allowBackorder(),
                        reservation.status(),
                        reservation.createdBy(),
                        reservation.expiresAt(),
                        reservation.version(),
                        reservation.createdAt(),
                        reservation.updatedAt()
                ));
        return toDomain(jpaRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<Reservation> findById(ReservationId id) {
        return jpaRepository.findById(id.value()).map(this::toDomain);
    }

    @Override
    public List<Reservation> findByReferenceId(String referenceId) {
        return jpaRepository.findByReferenceId(referenceId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Reservation> findOpenByReferenceId(String referenceId) {
        return jpaRepository.findByReferenceIdAndStatusIn(referenceId, OPEN_STATUSES)
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<Reservation> findByItemAndLocation(InventoryItemId itemId, StockLocationId locationId) {
        return jpaRepository.findByInventoryItemIdAndLocationId(itemId.value(), locationId.value())
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<Reservation> findExpiredOpenReservations(Instant now) {
        // Match command lock order: workflow first, reservation second. Query only scalars before locking
        // so a command finishing while we wait cannot leave stale managed reservations in this context.
        List<String> references = entityManager.createQuery(
                "select distinct r.referenceId from ReservationEntity r where r.status in :statuses "
                        + "and r.expiresAt <= :now and r.referenceId is not null order by r.referenceId", String.class)
                .setParameter("statuses", OPEN_STATUSES).setParameter("now", now).getResultList();
        for (String reference : references) {
            java.util.UUID orderId;
            try { orderId = java.util.UUID.fromString(reference); }
            catch (IllegalArgumentException legacyReference) { continue; }
            entityManager.find(com.abug.inventory.infrastructure.persistence.entity.InventoryCheckoutEntity.class,
                    orderId, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }
        return jpaRepository.findByStatusInAndExpiresAtIsNotNullAndExpiresAtLessThanEqual(OPEN_STATUSES, now)
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<Reservation> findAllByStatus(ReservationStatus status) {
        return jpaRepository.findByStatus(status).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Reservation> findAllOpen() {
        return jpaRepository.findByStatusIn(OPEN_STATUSES).stream().map(this::toDomain).toList();
    }

    private Reservation toDomain(ReservationEntity e) {
        return Reservation.reconstitute(
                new ReservationId(e.getId()),
                new InventoryItemId(e.getInventoryItemId()),
                new StockLocationId(e.getLocationId()),
                e.getQuantity(),
                e.getFulfilledQuantity(),
                e.getLineItemId(),
                e.getReferenceId(),
                e.getDescription(),
                e.isAllowBackorder(),
                e.getStatus(),
                e.getCreatedBy(),
                e.getExpiresAt(),
                e.getVersion(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}

