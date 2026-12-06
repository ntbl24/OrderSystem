package com.abug.catalog.infrastructure.persistence.media;

import com.abug.catalog.domain.MediaType;
import com.abug.catalog.domain.model.ProductMedia;
import jakarta.persistence.*;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "catalog_media")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductMediaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Version
    private Long version;
    @Column(name = "product_id", nullable = false)
    private UUID productId;
    @Column(name = "variant_id")
    private UUID variantId;
    @Column(nullable = false)
    private String resourceReference;
    private String url;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MediaType mediaType;
    @Column(name = "display_position")
    private int position;
    @Column(nullable = false)
    private boolean thumbnail;

    void apply(ProductMedia media) {
        productId = media.getProductId().value();
        variantId = media.getVariantId() == null ? null : media.getVariantId().value();
        resourceReference = media.getReference().resourceReference();
        url = media.getReference().url();
        mediaType = media.getMediaType();
        position = media.getPosition();
        thumbnail = media.isThumbnail();
    }

    public UUID getId() { return id; }
    public Long getVersion() { return version; }
    public UUID getProductId() { return productId; }
    public UUID getVariantId() { return variantId; }
    public String getResourceReference() { return resourceReference; }
    public String getUrl() { return url; }
    public MediaType getMediaType() { return mediaType; }
    public int getPosition() { return position; }
    public boolean isThumbnail() { return thumbnail; }
}
