package com.abug.catalog.domain.model;

import com.abug.catalog.domain.MediaType;
import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.valueobject.MediaId;
import com.abug.catalog.domain.valueobject.MediaReference;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.VariantId;
import java.util.Objects;

public class ProductMedia {
    private MediaId id;
    private Long version;
    private ProductId productId;
    private VariantId variantId;
    private MediaReference reference;
    private MediaType mediaType;
    private int position;
    private boolean thumbnail;

    private ProductMedia() {}

    public static ProductMedia create(ProductId productId, VariantId variantId, MediaReference reference,
                                      MediaType mediaType, int position, boolean thumbnail) {
        Objects.requireNonNull(productId, "ProductId is required");
        Objects.requireNonNull(reference, "Media reference is required");
        MediaType resolvedType = mediaType == null ? MediaType.IMAGE : mediaType;
        if (thumbnail && resolvedType != MediaType.IMAGE) {
            throw new BusinessRuleViolationException("Thumbnail must be an image");
        }
        ProductMedia media = new ProductMedia();
        media.productId = productId;
        media.variantId = variantId;
        media.reference = reference;
        media.mediaType = resolvedType;
        media.position = position;
        media.thumbnail = thumbnail;
        return media;
    }

    public static ProductMedia reconstitute(MediaId id, Long version, ProductId productId, VariantId variantId,
                                            MediaReference reference, MediaType mediaType, int position,
                                            boolean thumbnail) {
        ProductMedia media = new ProductMedia();
        media.id = id;
        media.version = version;
        media.productId = productId;
        media.variantId = variantId;
        media.reference = reference;
        media.mediaType = mediaType;
        media.position = position;
        media.thumbnail = thumbnail;
        return media;
    }

    public void reorder(int position) { this.position = position; }

    public void setThumbnail(boolean thumbnail) {
        if (thumbnail && mediaType != MediaType.IMAGE) {
            throw new BusinessRuleViolationException("Thumbnail must be an image");
        }
        this.thumbnail = thumbnail;
    }

    public MediaId getId() { return id; }
    public Long getVersion() { return version; }
    public ProductId getProductId() { return productId; }
    public VariantId getVariantId() { return variantId; }
    public MediaReference getReference() { return reference; }
    public MediaType getMediaType() { return mediaType; }
    public int getPosition() { return position; }
    public boolean isThumbnail() { return thumbnail; }
}
