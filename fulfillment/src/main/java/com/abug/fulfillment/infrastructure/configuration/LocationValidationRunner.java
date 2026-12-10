package com.abug.fulfillment.infrastructure.configuration;

import com.abug.fulfillment.application.port.out.InventoryGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class LocationValidationRunner implements ApplicationRunner {

    private final FulfillmentProperties properties;
    private final InventoryGateway inventoryGateway;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.getServices().getInventory().isValidateLocationOnStartup()) {
            return;
        }
        if (properties.getDefaultLocationId() == null) {
            log.warn("fulfillment.default-location-id is not configured");
            return;
        }
        boolean active = inventoryGateway.isLocationActive(properties.getDefaultLocationId());
        if (!active) {
            log.warn("Configured defaultLocationId={} could not be verified as active in Inventory",
                    properties.getDefaultLocationId());
        } else {
            log.info("Verified defaultLocationId={} is active in Inventory", properties.getDefaultLocationId());
        }
    }
}

