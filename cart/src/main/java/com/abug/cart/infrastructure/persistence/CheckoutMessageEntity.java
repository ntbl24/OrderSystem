package com.abug.cart.infrastructure.persistence;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@NoArgsConstructor
@Getter
@Table(
        name="cart_checkout_message",
        uniqueConstraints=@UniqueConstraint(
                name="uq_cart_checkout_operation",
                columnNames={"saga_id","operation_id"}
        )
)
public class CheckoutMessageEntity {
    @Id
    private UUID messageId;
    @Column(name="saga_id")
    private UUID sagaId;
    @Column(name="operation_id", length=200)
    private String operationId;
    @Column(length=64)
    private String fingerprint;
    @Column(columnDefinition="text")
    private String reply;
    @Column(nullable=false)
    private String outcome;
    private String sourceIdentity;
    private UUID leaseToken;
    private Instant leaseUntil;
    private Instant nextAttempt;
    private boolean sent;
    private int attempts;
    private Instant createdAt;


    public CheckoutMessageEntity(UUID messageId, UUID sagaId, String operationId, String fingerprint, String reply, String outcome, Instant createdAt) {
        this.messageId = messageId;
        this.sagaId = sagaId;
        this.operationId = operationId;
        this.fingerprint = fingerprint;
        this.reply = reply;
        this.outcome = outcome;
        this.createdAt = createdAt;
    }

    public CheckoutMessageEntity(UUID messageId, String outcome, String sourceIdentity,boolean sent, Instant createdAt) {
        this.messageId = messageId;
        this.outcome = outcome;
        this.sourceIdentity = sourceIdentity;
        this.createdAt = createdAt;
        this.sent = sent;
    }

    public void finishSent(boolean success, Instant now){
        this.sent = success;
        this.leaseUntil=null;
        this.leaseToken=null;
        this.nextAttempt=now.plusSeconds(Math.min(300, 1L << Math.min(this.attempts,8)));
    }

    public void lease(UUID token, Instant expired){
        this.leaseToken = token;
        this.leaseUntil = expired;
        this.attempts++;
    }
}
