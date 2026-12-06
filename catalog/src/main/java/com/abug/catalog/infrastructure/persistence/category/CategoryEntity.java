package com.abug.catalog.infrastructure.persistence.category;

import com.abug.catalog.domain.model.Category;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "catalog_categories",
        indexes = @Index(name = "idx_catalog_category_parent", columnList = "parent_id"),
        uniqueConstraints = @UniqueConstraint(name = "uk_catalog_category_handle", columnNames = "handle"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CategoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private String handle;
    @Column(length = 2000)
    private String description;
    @Column(name = "parent_id")
    private UUID parentId;
    @Column(nullable = false)
    private boolean active;
    @Version
    private Long version;
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    void apply(Category category) {
        name = category.getName();
        handle = category.getHandle().value();
        description = category.getDescription();
        parentId = category.getParentId() == null ? null : category.getParentId().value();
        active = category.isActive();
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getHandle() { return handle; }
    public String getDescription() { return description; }
    public UUID getParentId() { return parentId; }
    public boolean isActive() { return active; }
    public Long getVersion() { return version; }
}
