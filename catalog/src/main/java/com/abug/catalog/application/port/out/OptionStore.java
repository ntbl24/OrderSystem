package com.abug.catalog.application.port.out;

import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;
import java.util.Optional;

public interface OptionStore {
    Optional<ProductOption> findById(OptionId id);
    Optional<ProductOption> findByValueId(OptionValueId valueId);
    List<ProductOption> findByProductId(ProductId productId);
    ProductOption save(ProductOption option);
    void delete(OptionId id);
}
