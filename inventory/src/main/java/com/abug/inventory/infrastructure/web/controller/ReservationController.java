package com.abug.inventory.infrastructure.web.controller;

import com.abug.inventory.application.port.in.ReservationUseCase;
import com.abug.inventory.common.response.ApiResponse;
import com.abug.inventory.domain.valueobject.ReservationId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.infrastructure.web.dto.ReservationDtos.CreateReservationRequest;
import com.abug.inventory.infrastructure.web.dto.ReservationDtos.FulfillRequest;
import com.abug.inventory.infrastructure.web.dto.ReservationDtos.ReleaseRequest;
import com.abug.inventory.infrastructure.web.dto.ReservationDtos.ReservationResponse;
import com.abug.inventory.infrastructure.web.dto.ReservationDtos.UpdateManualReservationRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reservations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ReservationController {
    private final ReservationUseCase reservationUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<List<ReservationResponse>> createManual(@Valid @RequestBody CreateReservationRequest request) {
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

    @PutMapping("/{id}")
    public ApiResponse<ReservationResponse> updateManual(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateManualReservationRequest request
    ) {
        var updated = reservationUseCase.updateManualReservation(
                new ReservationUseCase.UpdateManualReservationCommand(
                        new ReservationId(id),
                        request.newQuantity(),
                        request.description(),
                        request.note()
                ));
        return ApiResponse.success(ReservationResponse.from(updated));
    }

    @PostMapping("/{id}/release")
    public ApiResponse<ReservationResponse> releaseById(
            @PathVariable UUID id,
            @RequestBody(required = false) ReleaseRequest request
    ) {
        var released = reservationUseCase.releaseById(
                new ReservationId(id),
                request != null ? request.note() : null
        );
        return ApiResponse.success(ReservationResponse.from(released));
    }

    @PostMapping("/{id}/fulfill")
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

    @GetMapping("/{id}")
    public ApiResponse<ReservationResponse> getById(@PathVariable UUID id) {
        return ApiResponse.success(ReservationResponse.from(
                reservationUseCase.getReservation(new ReservationId(id))));
    }

    @GetMapping
    public ApiResponse<List<ReservationResponse>> listByReference(@RequestParam String referenceId) {
        return ApiResponse.success(reservationUseCase.listByReferenceId(referenceId).stream()
                .map(ReservationResponse::from).toList());
    }
}

