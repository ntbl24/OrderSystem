package com.abug.inventory.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "inventory_checkout_messages")
@Getter
@NoArgsConstructor
public class InventoryMessageEntity {
    @Id private UUID messageId;
    @Column(nullable = false, length = 64) private String fingerprint;
    public InventoryMessageEntity(UUID messageId, String fingerprint) {
        this.messageId = messageId; this.fingerprint = fingerprint;
    }
}
