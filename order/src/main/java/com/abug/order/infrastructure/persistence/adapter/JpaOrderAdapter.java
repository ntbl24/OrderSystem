package com.abug.order.infrastructure.persistence.adapter;

import com.abug.order.application.port.out.OrderRepository;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.OrderStatus;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.domain.valueobject.CartId;
import com.abug.order.domain.valueobject.OrderId;
import com.abug.order.domain.valueobject.OrderNumber;
import com.abug.order.infrastructure.persistence.OrderPersistenceMapper;
import com.abug.order.infrastructure.persistence.jpa.OrderJpaRepository;
import com.abug.order.infrastructure.persistence.entity.OrderEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
@Transactional
public class JpaOrderAdapter implements OrderRepository {
    private final OrderJpaRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findById(OrderId id) {
        return repository.findById(id.value()).map(OrderPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Order> lockById(OrderId id) {
        return repository.lockById(id.value()).map(OrderPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findByOrderNumber(OrderNumber orderNumber) {
        return repository.findByOrderNumber(orderNumber.value()).map(OrderPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findByCartId(CartId cartId) {
        return repository.findByCartId(cartId.value()).map(OrderPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findByIdempotencyKey(String idempotencyKey) {
        return repository.findByIdempotencyKey(idempotencyKey).map(OrderPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findByUserId(UserId userId) {
        return repository.findTop100ByUserIdOrderByCreatedAtDesc(userId.value()).stream()
                .map(OrderPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Order> findAll(OrderStatus status, Pageable pageable) {
        Page<OrderEntity> page = status == null
                ? repository.findAll(pageable)
                : repository.findByStatus(status, pageable);
        return page.map(OrderPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderId> expiredIds(Instant now) {
        return repository.findTop100ByStatusAndExpiresAtLessThanEqualOrderById(OrderStatus.PENDING, now).stream()
                .map(e -> OrderId.of(e.getId()))
                .toList();
    }

    @Override
    public Order save(Order order) {
        OrderEntity existing = repository.findById(order.getId().value()).orElse(null);
        if (existing == null) {
            try {
                OrderEntity created = OrderPersistenceMapper.toNewEntity(order);
                return OrderPersistenceMapper.toDomain(repository.saveAndFlush(created));
            } catch (DataIntegrityViolationException ex) {
                throw new AppException(ErrorCode.ORDER_EXISTED, "Duplicate order cart_id or idempotency_key");
            }
        }

        if (!Objects.equals(existing.getRowVersion(), order.getRowVersion())) {
            throw new ObjectOptimisticLockingFailureException(OrderEntity.class, order.getId().value());
        }

        OrderPersistenceMapper.copyMutableState(order, existing);
        try {
            return OrderPersistenceMapper.toDomain(repository.saveAndFlush(existing));
        } catch (DataIntegrityViolationException ex) {
            throw new AppException(ErrorCode.CONFLICT, "Order persistence conflict");
        }
    }
}
