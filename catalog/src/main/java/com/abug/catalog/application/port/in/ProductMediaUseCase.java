package com.abug.catalog.application.port.in;

import com.abug.catalog.application.command.MediaCommand;
import com.abug.catalog.domain.model.ProductMedia;
import com.abug.catalog.domain.valueobject.MediaId;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.VariantId;
import java.util.List;

public interface ProductMediaUseCase {
    ProductMedia add(ProductId productId, MediaCommand command);
    void remove(MediaId id);
    void reorder(ProductId productId, List<MediaId> mediaIds);
    void setThumbnail(ProductId productId, MediaId mediaId);
    ProductMedia assignVariant(VariantId variantId, MediaCommand command);
    void removeVariant(VariantId variantId, MediaId mediaId);
    List<ProductMedia> list(ProductId productId);
}

