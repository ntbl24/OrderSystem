package com.abug.order.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

@Entity
@Table(
        name="checkout_outbox",
        indexes=@Index(
                name="idx_checkout_outbox_due",
                columnList="available_at,published_at"),
        uniqueConstraints=@UniqueConstraint(
                name="uq_checkout_outbox_operation",
                columnNames="operation_id"
        )
)
@NoArgsConstructor
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CheckoutOutboxEntity {
    @Id
    UUID id;
    @Column(name="operation_id",nullable=false,length=200)
    String operationId;
    @Column(nullable=false)
    String topic;
    @Column(nullable=false)
    UUID sagaId;
    @Column(nullable=false,columnDefinition="text")
    String body;
    @Column(name="available_at",nullable=false)
    Instant availableAt;
    @Column(name="published_at")
    Instant publishedAt;
    UUID leaseToken;
    Instant leaseUntil;
    int attempts;
    @Version
    Long version;


    public CheckoutOutboxEntity(UUID id, String operationId, String topic, UUID sagaId, String body, Instant availableAt) {
        this.id = id;
        this.operationId = operationId;
        this.topic = topic;
        this.sagaId = sagaId;
        this.body = body;
        this.availableAt = availableAt;
    }

    public void redeliver(Instant now){
        this.publishedAt = null;
        this.availableAt = now;
    }

    public void lease(UUID token, Instant leaseUntil){
        this.leaseToken = token;
        this.leaseUntil = leaseUntil;
    }

    public void releaseLease(){
        this.leaseToken = null;
        this.leaseUntil = null;
    }

    public void retry(Instant availableAt){
        this.attempts++;
        this.availableAt = availableAt;
    }

    public void publish(Instant now){
        this.publishedAt = now;
    }
}
