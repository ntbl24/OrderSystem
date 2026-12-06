package com.abug.catalog.infrastructure.persistence.category;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "catalog_product_categories",
        uniqueConstraints = @UniqueConstraint(name = "uk_catalog_product_category", columnNames = {"product_id", "category_id"}))
public class ProductCategoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "product_id")
    private UUID productId;
    @Column(name = "category_id")
    private UUID categoryId;

    protected ProductCategoryEntity() {}

    public ProductCategoryEntity(UUID productId, UUID categoryId) {
        this.productId = productId;
        this.categoryId = categoryId;
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public UUID getCategoryId() { return categoryId; }
}
