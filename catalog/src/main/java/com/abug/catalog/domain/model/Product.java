package com.abug.catalog.domain.model;

import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.valueobject.ProductId;
import java.time.Instant;
import java.util.Objects;

public class Product {
    private ProductId id;
    private Long version;
    private String title;
    private Handle handle;
    private String subtitle;
    private String description;
    private String brand;
    private String thumbnailUrl;
    private ProductStatus status;
    private Instant publishedAt;
    private Instant createdAt;
    private Instant updatedAt;

    private Product() {}

    public static Product create(String title, Handle handle, String subtitle, String description, String brand) {
        Product product = new Product();
        product.status = ProductStatus.DRAFT;
        product.updateDetails(title, handle, subtitle, description, brand);
        return product;
    }

    public static Product reconstitute(ProductId id, Long version, String title, Handle handle, String subtitle,
                                       String description, String brand, String thumbnailUrl, ProductStatus status,
                                       Instant publishedAt, Instant createdAt, Instant updatedAt) {
        Product product = new Product();
        product.id = id;
        product.version = version;
        product.title = title;
        product.handle = handle;
        product.subtitle = subtitle;
        product.description = description;
        product.brand = brand;
        product.thumbnailUrl = thumbnailUrl;
        product.status = status;
        product.publishedAt = publishedAt;
        product.createdAt = createdAt;
        product.updatedAt = updatedAt;
        return product;
    }

    public void updateDetails(String title, Handle handle, String subtitle, String description, String brand) {
        if (title == null || title.isBlank()) {
            throw new BusinessRuleViolationException("Title is required");
        }
        this.title = title.trim();
        this.handle = Objects.requireNonNull(handle, "Handle is required");
        this.subtitle = subtitle;
        this.description = description;
        this.brand = brand;
    }

    public void changeThumbnail(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    public void publish(boolean hasActiveVariant) {
        if (!hasActiveVariant) {
            throw new BusinessRuleViolationException("Product must have an active variant before publishing");
        }
        if (status == ProductStatus.ARCHIVED) {
            throw new BusinessRuleViolationException("Archived product cannot be published");
        }
        status = ProductStatus.PUBLISHED;
        publishedAt = Instant.now();
    }

    public void unpublish() {
        if (status == ProductStatus.ARCHIVED) {
            throw new BusinessRuleViolationException("Archived product cannot be unpublished");
        }
        if (status == ProductStatus.PUBLISHED) {
            status = ProductStatus.DRAFT;
        }
        publishedAt = null;
    }

    public void archive() {
        status = ProductStatus.ARCHIVED;
        publishedAt = null;
    }

    public void restore() {
        if (status == ProductStatus.ARCHIVED) {
            status = ProductStatus.DRAFT;
        }
        publishedAt = null;
    }

    public boolean isPublished() {
        return status == ProductStatus.PUBLISHED;
    }

    public boolean isArchived() {
        return status == ProductStatus.ARCHIVED;
    }

    public ProductId getId() { return id; }
    public Long getVersion() { return version; }
    public String getTitle() { return title; }
    public Handle getHandle() { return handle; }
    public String getSubtitle() { return subtitle; }
    public String getDescription() { return description; }
    public String getBrand() { return brand; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public ProductStatus getStatus() { return status; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
