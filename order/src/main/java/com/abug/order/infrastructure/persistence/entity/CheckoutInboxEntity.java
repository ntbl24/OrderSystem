package com.abug.order.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name="checkout_inbox")
@NoArgsConstructor
@AllArgsConstructor
@Getter
public class CheckoutInboxEntity {
    @Id
    private UUID messageId;
    @Column(nullable=false,length=64)
    private String payloadHash;
    @Column(nullable=false)
    private Instant receivedAt;
}
