package com.abug.catalog.infrastructure.persistence.product;

import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.model.Product;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "catalog_products", indexes = {
        @Index(name = "idx_catalog_product_handle", columnList = "handle", unique = true),
        @Index(name = "idx_catalog_product_status", columnList = "status")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Version
    private Long version;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 255)
    private String handle;

    private String subtitle;
    @Column(length = 4000)
    private String description;
    private String brand;
    private String thumbnailUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ProductStatus status;

    private Instant publishedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    void apply(Product product) {
        title = product.getTitle();
        handle = product.getHandle().value();
        subtitle = product.getSubtitle();
        description = product.getDescription();
        brand = product.getBrand();
        thumbnailUrl = product.getThumbnailUrl();
        status = product.getStatus();
        publishedAt = product.getPublishedAt();
    }

    public UUID getId() { return id; }
    public Long getVersion() { return version; }
    public String getTitle() { return title; }
    public String getHandle() { return handle; }
    public String getSubtitle() { return subtitle; }
    public String getDescription() { return description; }
    public String getBrand() { return brand; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public ProductStatus getStatus() { return status; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
