package com.abug.order.infrastructure.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.NoArgsConstructor;

@Entity
@Table(name="checkout_inbox")
@NoArgsConstructor
public class CheckoutInboxEntity {
    @Id UUID messageId;
    @Column(nullable=false,length=64) String payloadHash;
    @Column(nullable=false) Instant receivedAt;
}
