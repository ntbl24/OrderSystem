package com.abug.order.infrastructure.persistence.jpa;

import java.util.UUID;

import com.abug.order.infrastructure.persistence.entity.CheckoutInboxEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckoutInboxJpaRepository extends JpaRepository<CheckoutInboxEntity,UUID> {}
