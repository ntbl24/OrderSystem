package com.abug.catalog.application.port.out;

import com.abug.catalog.domain.model.ProductMedia;
import com.abug.catalog.domain.valueobject.MediaId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;
import java.util.Optional;

public interface ProductMediaStore {
    Optional<ProductMedia> findById(MediaId id);
    List<ProductMedia> findByProductId(ProductId productId);
    ProductMedia save(ProductMedia media);
    List<ProductMedia> saveAll(List<ProductMedia> media);
    void delete(MediaId id);
}
