package com.abug.order.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckoutInboxJpaRepository extends JpaRepository<CheckoutInboxEntity,UUID> {}
