package com.abug.catalog.application.usecase.media;

import com.abug.catalog.application.command.MediaCommand;
import com.abug.catalog.application.port.in.ProductMediaUseCase;
import com.abug.catalog.application.port.out.CatalogEventPort;
import com.abug.catalog.application.port.out.ProductMediaStore;
import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.MediaType;
import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.exception.ResourceNotFoundException;
import com.abug.catalog.domain.model.ProductMedia;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.MediaId;
import com.abug.catalog.domain.valueobject.MediaReference;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.domain.model.Variant;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductMediaService implements ProductMediaUseCase {
    private final ProductStore products;
    private final VariantStore variants;
    private final ProductMediaStore media;
    private final CatalogEventPort events;

    @Override
    public ProductMedia add(ProductId productId, MediaCommand command) {
        Product product = lockProduct(productId);
        VariantId variantId = command.variantId() == null ? null : VariantId.of(command.variantId());
        validateVariantBelongsToProduct(variantId, productId);
        MediaReference reference = MediaReference.of(command.resourceReference(), command.url());
        List<ProductMedia> productMedia = media.findByProductId(productId);
        boolean isThumbnail = Boolean.TRUE.equals(command.thumbnail());
        if (isThumbnail) {
            productMedia.forEach(item -> item.setThumbnail(false));
            media.saveAll(productMedia);
            product.changeThumbnail(reference.preferredDisplayUrl());
            products.save(product);
        }
        ProductMedia created = ProductMedia.create(
                productId,
                variantId,
                reference,
                command.mediaType() == null ? MediaType.IMAGE : command.mediaType(),
                position(command.position()),
                isThumbnail
        );
        ProductMedia saved = media.save(created);
        events.record("catalog.product-media.added.v1", productId.value());
        return saved;
    }

    @Override
    public void remove(MediaId id) {
        ProductMedia item = get(id);
        Product product = lockProduct(item.getProductId());
        if (item.isThumbnail()) {
            product.changeThumbnail(null);
            products.save(product);
        }
        media.delete(id);
        events.record("catalog.product-media.removed.v1", item.getProductId().value());
    }

    @Override
    public void reorder(ProductId productId, List<MediaId> mediaIds) {
        lockProduct(productId);
        if (mediaIds == null || mediaIds.size() != mediaIds.stream().distinct().count()) {
            throw new BusinessRuleViolationException("Media order must contain unique IDs");
        }
        List<ProductMedia> items = media.findByProductId(productId);
        Set<MediaId> existingIds = items.stream().map(ProductMedia::getId).collect(Collectors.toSet());
        if (items.size() != mediaIds.size() || !existingIds.equals(Set.copyOf(mediaIds))) {
            throw new BusinessRuleViolationException("Media order must include every product media exactly once");
        }
        var positionById = new HashMap<MediaId, Integer>();
        for (int i = 0; i < mediaIds.size(); i++) {
            positionById.put(mediaIds.get(i), i);
        }
        items.forEach(item -> item.reorder(positionById.get(item.getId())));
        media.saveAll(items);
        events.record("catalog.product-media.reordered.v1", productId.value());
    }

    @Override
    public void setThumbnail(ProductId productId, MediaId mediaId) {
        Product product = lockProduct(productId);
        List<ProductMedia> productMedia = media.findByProductId(productId);
        ProductMedia selected = productMedia.stream().filter(item -> item.getId().equals(mediaId)).findFirst()
                .orElseThrow(() -> new BusinessRuleViolationException(
                        "Thumbnail must be an image belonging to the product"));
        if (selected.getMediaType() != MediaType.IMAGE) {
            throw new BusinessRuleViolationException("Thumbnail must be an image belonging to the product");
        }
        productMedia.forEach(item -> item.setThumbnail(item.getId().equals(mediaId)));
        media.saveAll(productMedia);
        product.changeThumbnail(selected.getReference().preferredDisplayUrl());
        products.save(product);
        events.record("catalog.product.thumbnail-changed.v1", productId.value());
    }

    @Override
    public ProductMedia assignVariant(VariantId variantId, MediaCommand command) {
        Variant variant = variants.findById(variantId)
                .orElseThrow(() -> new ResourceNotFoundException("Variant not found"));
        MediaCommand variantCommand = new MediaCommand(variantId.value(), command.resourceReference(), command.url(),
                command.mediaType(), command.position(), command.thumbnail());
        return add(variant.getProductId(), variantCommand);
    }

    @Override
    public void removeVariant(VariantId variantId, MediaId mediaId) {
        ProductMedia item = get(mediaId);
        if (!variantId.equals(item.getVariantId())) {
            throw new ResourceNotFoundException("Variant media not found");
        }
        remove(mediaId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductMedia> list(ProductId productId) {
        requireProduct(productId);
        return media.findByProductId(productId);
    }

    private ProductMedia get(MediaId id) {
        return media.findById(id).orElseThrow(() -> new ResourceNotFoundException("Media not found"));
    }

    private void requireProduct(ProductId id) {
        if (!products.existsById(id)) {
            throw new ResourceNotFoundException("Product not found");
        }
    }

    private Product lockProduct(ProductId id) {
        return products.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private void validateVariantBelongsToProduct(VariantId variantId, ProductId productId) {
        if (variantId == null) return;
        Variant variant = variants.findById(variantId)
                .orElseThrow(() -> new ResourceNotFoundException("Variant not found"));
        if (!variant.getProductId().equals(productId)) {
            throw new BusinessRuleViolationException("Variant does not belong to this product");
        }
    }

    private static int position(Integer position) {
        return position == null ? 0 : position;
    }
}
