package com.abug.fulfillment.infrastructure.external;

import com.abug.fulfillment.application.port.out.InventoryGateway;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.common.response.ApiResponse;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Slf4j
@Component
public class HttpInventoryGateway implements InventoryGateway {

    private final RestClient inventoryRestClient;

    public HttpInventoryGateway(@Qualifier("inventoryRestClient") RestClient inventoryRestClient) {
        this.inventoryRestClient = inventoryRestClient;
    }

    @Override
    public void consumeReservation(UUID reservationId, int quantity, String idempotencyReferenceId, String note) {
        try {
            FulfillReservationRequest body = new FulfillReservationRequest(quantity, idempotencyReferenceId, note);
            inventoryRestClient.post()
                    .uri("/internal/reservations/{id}/fulfill", reservationId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.error("Inventory consume failed reservationId={} ref={}: {}",
                    reservationId, idempotencyReferenceId, ex.getMessage());
            throw new AppException(ErrorCode.INVENTORY_CONSUME_FAILED, ex.getMessage());
        }
    }

    @Override
    public boolean isLocationActive(UUID locationId) {
        try {
            ApiResponse<LocationSummary> response = inventoryRestClient.get()
                    .uri("/locations/{id}", locationId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null && response.isSuccess()
                    && response.getData() != null && response.getData().isActive();
        } catch (Exception ex) {
            log.warn("Could not verify location {} from Inventory: {}", locationId, ex.getMessage());
            return false;
        }
    }

    public record FulfillReservationRequest(int quantity, String referenceId, String note) {
    }

    public record LocationSummary(UUID id, String name, boolean isDefault, boolean isActive) {
    }
}

