package com.abug.fulfillment.infrastructure.persistence.entity;

import com.abug.fulfillment.domain.model.HoldReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "fulfillment_hold", indexes = {
        @Index(name = "idx_fulfillment_hold_fo_id", columnList = "fulfillment_order_id")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentHoldEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "fulfillment_order_id", nullable = false, updatable = false)
    private UUID fulfillmentOrderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private HoldReason reason;

    @Column(length = 500)
    private String note;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "released_at")
    private Instant releasedAt;

    @Column(name = "released_by", length = 128)
    private String releasedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public boolean isActive() {
        return releasedAt == null;
    }

    public static FulfillmentHoldEntity create(UUID fulfillmentOrderId, HoldReason reason, String note, String createdBy) {
        FulfillmentHoldEntity entity = new FulfillmentHoldEntity();
        entity.id = UUID.randomUUID();
        entity.fulfillmentOrderId = fulfillmentOrderId;
        entity.reason = reason;
        entity.note = note;
        entity.createdBy = createdBy;
        return entity;
    }
}

