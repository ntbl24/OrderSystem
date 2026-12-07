package com.abug.cart.infrastructure.persistence;

import com.abug.cart.application.port.out.CartRepository;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.CartStatus;
import com.abug.cart.domain.valueobject.UserId;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
@Transactional
public class JpaCartAdapter implements CartRepository {
    private static final List<CartStatus> OPEN_STATUSES = List.of(CartStatus.ACTIVE, CartStatus.CHECKOUT_PENDING);

    private final CartJpaRepository repository;
    private final EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public Optional<Cart> findById(CartId id) {
        return repository.findById(id.value()).map(CartPersistenceMapper::domain);
    }

    @Override
    public Optional<Cart> lockById(CartId id) {
        return repository.lockById(id.value()).map(CartPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cart> findActiveByUserId(UserId userId) {
        return repository.findByUserIdAndStatusIn(userId.value(), OPEN_STATUSES)
                .map(CartPersistenceMapper::domain);
    }

    @Override
    public Cart save(Cart cart) {
        CartEntity existing = repository.findById(cart.getId().value()).orElse(null);
        if (existing == null) {
            CartEntity created = new CartEntity(
                    cart.getId().value(),
                    cart.getUserId() == null ? null : cart.getUserId().value(),
                    cart.getEmail(),
                    cart.getCurrencyCode(),
                    cart.getStatus(),
                    cart.getSubtotal(),
                    cart.getDiscountTotal(),
                    cart.getShippingTotal(),
                    cart.getTaxTotal(),
                    cart.getTotal(),
                    cart.getOrderId() == null ? null : cart.getOrderId().value(),
                    cart.getExpiresAt()
            );
            CartPersistenceMapper.copy(cart, created);
            try {
                return CartPersistenceMapper.domain(repository.saveAndFlush(created));
            } catch (DataIntegrityViolationException ex) {
                throw new AppException(ErrorCode.CART_EXISTED, "Active cart already exists for user");
            }
        }

        if (!Objects.equals(existing.getRowVersion(), cart.getRowVersion())) {
            throw new ObjectOptimisticLockingFailureException(CartEntity.class, cart.getId().value());
        }

        // Flush deletions before re-inserting items/addresses to respect unique constraints.
        existing.getItems().clear();
        existing.getAddresses().clear();
        entityManager.flush();

        CartPersistenceMapper.copy(cart, existing);
        try {
            return CartPersistenceMapper.domain(repository.saveAndFlush(existing));
        } catch (DataIntegrityViolationException ex) {
            throw new AppException(ErrorCode.CONFLICT, "Cart update conflict");
        }
    }

    @Override
    public void deleteById(CartId id) {
        repository.deleteById(id.value());
    }
}
