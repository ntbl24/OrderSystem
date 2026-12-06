package com.abug.catalog.infrastructure.persistence.option;

import com.abug.catalog.application.port.out.OptionStore;
import com.abug.catalog.domain.model.OptionValue;
import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class OptionPersistenceTest {
    @Autowired private OptionStore options;
    @Autowired private OptionValueRepository values;

    @Test
    void saveAndUpdate_roundTripsOptionValueIdentity() {
        ProductId productId = ProductId.of(UUID.randomUUID());
        ProductOption option = ProductOption.create(productId, "Size", 0);
        OptionValue added = option.addValue("Medium", 0);

        ProductOption saved = options.save(option);
        ProductOption loaded = options.findById(saved.getId()).orElseThrow();
        loaded.updateValue(added.id(), "Large", 1);
        ProductOption updated = options.save(loaded);

        assertThat(updated.getValues()).containsExactly(new OptionValue(added.id(), "Large", 1));

        loaded = options.findById(saved.getId()).orElseThrow();
        loaded.removeValue(added.id());
        options.save(loaded);
        values.flush();

        assertThat(values.findById(added.id().value())).isEmpty();
    }
}
