package com.abug.catalog.application.port.in;

import com.abug.catalog.application.command.OptionCommand;
import com.abug.catalog.application.command.OptionValueCommand;
import com.abug.catalog.domain.model.OptionValue;
import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;

public interface OptionUseCase {
    ProductOption create(ProductId productId, OptionCommand command);
    ProductOption update(OptionId id, OptionCommand command);
    void delete(OptionId id);
    List<ProductOption> list(ProductId productId);
    OptionValue addValue(OptionId optionId, OptionValueCommand command);
    OptionValue updateValue(OptionValueId id, OptionValueCommand command);
    void removeValue(OptionValueId id);
}

