package com.abug.catalog.application.port.in;

import com.abug.catalog.application.command.VariantCommand;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.domain.model.Variant;
import java.util.List;

public interface VariantUseCase {
    Variant create(ProductId productId, VariantCommand command);
    Variant update(VariantId id, VariantCommand command);
    void delete(VariantId id);
    void archive(VariantId id);
    Variant get(VariantId id);
    Variant getBySku(Sku sku);
    List<Variant> listByProduct(ProductId productId);
    List<Variant> getBulk(List<VariantId> ids);
}

