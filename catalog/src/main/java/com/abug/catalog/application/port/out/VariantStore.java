package com.abug.catalog.application.port.out;

import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.domain.model.Variant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface VariantStore {
    Optional<Variant> findById(VariantId id);
    Optional<Variant> findBySku(Sku sku);
    List<Variant> findByProductId(ProductId productId);
    List<Variant> findAllById(Collection<VariantId> ids);
    Variant save(Variant variant);
    void delete(VariantId id);
    boolean existsBySku(Sku sku);
    boolean existsByProductId(ProductId productId);
    boolean existsByOptionValueId(OptionValueId optionValueId);
    long countActiveByProductId(ProductId productId);
}
