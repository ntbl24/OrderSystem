package com.abug.fulfillment.infrastructure.provider;

import com.abug.fulfillment.application.port.out.provider.FulfillmentProvider;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class ManualFulfillmentProvider implements FulfillmentProvider {

    private static final ProviderCapabilities CAPABILITIES = new ProviderCapabilities(
            false,
            true,
            true,
            true,
            false,
            false
    );

    @Override
    public String providerId() {
        return "manual";
    }

    @Override
    public ProviderCapabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public CreateShipmentResult createShipment(CreateShipmentCommand command) {
        return new CreateShipmentResult(
                true,
                false,
                command.providerReference(),
                command.trackingNumber(),
                command.trackingUrl(),
                null,
                null
        );
    }

    @Override
    public Optional<CreateShipmentResult> findByReference(String referenceId) {
        return Optional.empty();
    }

    @Override
    public CancelShipmentResult cancelShipment(CancelShipmentCommand command) {
        return new CancelShipmentResult(true, null);
    }

    @Override
    public List<TrackingEvent> retrieveTracking(TrackingQuery query) {
        return List.of();
    }

    @Override
    public boolean verifyWebhook(WebhookRequest request) {
        return false;
    }

    @Override
    public List<TrackingEvent> parseWebhook(WebhookRequest request) {
        return List.of();
    }
}

