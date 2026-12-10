package com.abug.order.infrastructure.persistence.jpa;

import com.abug.order.domain.OrderStatus;
import com.abug.order.infrastructure.persistence.entity.OrderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from OrderEntity e where e.id = :id")
    Optional<OrderEntity> lockById(@Param("id") UUID id);

    Optional<OrderEntity> findByOrderNumber(String orderNumber);

    Optional<OrderEntity> findByCartId(UUID cartId);

    Optional<OrderEntity> findByIdempotencyKey(String idempotencyKey);

    List<OrderEntity> findTop100ByUserIdOrderByCreatedAtDesc(UUID userId);

    Page<OrderEntity> findByStatus(OrderStatus status, Pageable pageable);

    List<OrderEntity> findTop100ByStatusAndExpiresAtLessThanEqualOrderById(OrderStatus status, Instant now);
}
