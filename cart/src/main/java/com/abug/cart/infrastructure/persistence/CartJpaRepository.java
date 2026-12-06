package com.abug.cart.infrastructure.persistence;

import com.abug.cart.domain.CartStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface CartJpaRepository extends JpaRepository<CartEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from CartEntity e where e.id = :id")
    Optional<CartEntity> lockById(@Param("id") UUID id);

    Optional<CartEntity> findByUserIdAndStatusIn(UUID userId, Collection<CartStatus> statuses);

    Optional<CartEntity> findByActiveUserId(UUID activeUserId);
}
