package com.abug.fulfillment.infrastructure.configuration;

import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentProviderEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentProviderJpaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProviderBootstrapRunner implements ApplicationRunner {

    private static final String MANUAL_CAPABILITIES = """
            {"supports_rate_calculation":false,"supports_create_shipment":true,"supports_cancel_shipment":true,"supports_tracking":true,"supports_webhook":false,"supports_label_document":false}""";

    private final FulfillmentProviderJpaRepository providerRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!providerRepository.existsById("manual")) {
            providerRepository.save(FulfillmentProviderEntity.create(
                    "manual",
                    "Manual Fulfillment",
                    true,
                    MANUAL_CAPABILITIES,
                    null
            ));
            log.info("Bootstrapped default fulfillment provider: manual");
        }
    }
}

