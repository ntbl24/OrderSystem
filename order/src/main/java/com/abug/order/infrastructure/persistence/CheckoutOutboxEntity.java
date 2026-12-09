package com.abug.order.infrastructure.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.NoArgsConstructor;

@Entity
@Table(name="checkout_outbox",indexes=@Index(name="idx_checkout_outbox_due",columnList="available_at,published_at"),
    uniqueConstraints=@UniqueConstraint(name="uq_checkout_outbox_operation",columnNames="operation_id"))
@NoArgsConstructor
public class CheckoutOutboxEntity {
    @Id UUID id;
    @Column(name="operation_id",nullable=false,length=200) String operationId;
    @Column(nullable=false) String topic;
    @Column(nullable=false) UUID sagaId;
    @Column(nullable=false,columnDefinition="text") String body;
    @Column(name="available_at",nullable=false) Instant availableAt;
    @Column(name="published_at") Instant publishedAt;
    UUID leaseToken;
    Instant leaseUntil;
    int attempts;
    @Version Long version;
}
