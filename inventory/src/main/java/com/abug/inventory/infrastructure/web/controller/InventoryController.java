package com.abug.inventory.infrastructure.web.controller;

import com.abug.inventory.application.port.in.AvailabilityQueryUseCase;
import com.abug.inventory.application.port.in.ReservationUseCase;
import com.abug.inventory.common.response.ApiResponse;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.ReservationId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.domain.valueobject.VariantId;
import com.abug.inventory.infrastructure.web.dto.InventoryLevelDtos.InventoryLevelResponse;
import com.abug.inventory.infrastructure.web.dto.ReservationDtos.CreateReservationRequest;
import com.abug.inventory.infrastructure.web.dto.ReservationDtos.FulfillRequest;
import com.abug.inventory.infrastructure.web.dto.ReservationDtos.ReservationResponse;
import com.abug.inventory.infrastructure.web.dto.ReservationDtos.RestockRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('inventory:write', 'ROLE_ADMIN', 'ROLE_INTERNAL')")
public class InventoryController {
    private final ReservationUseCase reservationUseCase;
    private final AvailabilityQueryUseCase availabilityQueryUseCase;

    /**
     * Legacy /internal/reserve contract preserved for Order/Checkout callers.
     */
    @PostMapping("/reserve")
    @ResponseStatus(HttpStatus.OK)
    public void reserve(@Valid @RequestBody ReserveRequest request) {
        reservationUseCase.reserve(new ReservationUseCase.ReserveStockCommand(
                request.reservationId(),
                null,
                false,
                null,
                "Order reservation " + request.reservationId(),
                request.items().stream()
                        .map(item -> new ReservationUseCase.ReserveLine(item.productId(), item.quantity(), null))
                        .toList()
        ));
    }

    /**
     * Legacy /internal/settle contract preserved for OrderService ProductClient.
     */
    @PostMapping("/settle")
    @ResponseStatus(HttpStatus.OK)
    public void settle(@Valid @RequestBody SettleRequest request) {
        reservationUseCase.settle(new ReservationUseCase.SettleStockCommand(
                request.reservationId(),
                request.action(),
                request.items().stream()
                        .map(item -> new ReservationUseCase.SettleLine(item.productId(), item.quantity()))
                        .toList()
        ));
    }

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<List<ReservationResponse>> reserveWithDetails(
            @Valid @RequestBody CreateReservationRequest request
    ) {
        var created = reservationUseCase.reserve(new ReservationUseCase.ReserveStockCommand(
                request.referenceId(),
                request.locationId() != null ? new StockLocationId(request.locationId()) : null,
                request.allowBackorder(),
                request.expiresAt(),
                request.description(),
                request.lines().stream()
                        .map(l -> new ReservationUseCase.ReserveLine(l.targetId(), l.quantity(), l.lineItemId()))
                        .toList()
        ));
        return ApiResponse.success(created.stream().map(ReservationResponse::from).toList());
    }

    @PostMapping("/reservations/{id}/fulfill")
    public ApiResponse<ReservationResponse> fulfill(
            @PathVariable UUID id,
            @Valid @RequestBody FulfillRequest request
    ) {
        var fulfilled = reservationUseCase.fulfill(new ReservationUseCase.FulfillReservationCommand(
                new ReservationId(id),
                request.quantity(),
                request.referenceId(),
                request.note()
        ));
        return ApiResponse.success(ReservationResponse.from(fulfilled));
    }

    @PostMapping("/restock")
    public ApiResponse<InventoryLevelResponse> restock(@Valid @RequestBody RestockRequest request) {
        var level = reservationUseCase.restock(new ReservationUseCase.RestockCommand(
                new InventoryItemId(request.inventoryItemId()),
                new StockLocationId(request.locationId()),
                request.quantity(),
                request.sellable(),
                request.referenceId(),
                request.note()
        ));
        return ApiResponse.success(InventoryLevelResponse.from(level));
    }

    @PostMapping("/availability/check")
    public ApiResponse<List<AvailabilityQueryUseCase.AvailabilitySummary>> checkAvailability(
            @RequestBody List<UUID> variantIds,
            @RequestParam(required = false) UUID locationId
    ) {
        return ApiResponse.success(availabilityQueryUseCase.checkVariantsAvailability(
                variantIds.stream().map(VariantId::new).toList(),
                locationId != null ? new StockLocationId(locationId) : null
        ));
    }

    public record ReserveRequest(String reservationId, List<ReserveLine> items) {}
    public record ReserveLine(String productId, int quantity) {}
    public record SettleRequest(
            String reservationId,
            ReservationUseCase.SettleAction action,
            List<ReserveLine> items
    ) {}
}

