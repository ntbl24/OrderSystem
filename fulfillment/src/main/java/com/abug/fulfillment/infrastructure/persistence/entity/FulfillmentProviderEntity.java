package com.abug.fulfillment.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "fulfillment_provider")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentProviderEntity {

    @Id
    @Column(nullable = false, updatable = false, length = 64)
    private String id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "is_enabled", nullable = false)
    private boolean enabled = true;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String capabilities;

    @Column(name = "config_ref", length = 255)
    private String configRef;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static FulfillmentProviderEntity create(String id, String name, boolean enabled, String capabilities, String configRef) {
        FulfillmentProviderEntity entity = new FulfillmentProviderEntity();
        entity.id = id;
        entity.name = name;
        entity.enabled = enabled;
        entity.capabilities = capabilities;
        entity.configRef = configRef;
        return entity;
    }
}

