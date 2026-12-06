package com.abug.inventory.infrastructure.web.controller;

import com.abug.inventory.application.port.in.StockLocationUseCase;
import com.abug.inventory.common.response.ApiResponse;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.infrastructure.web.dto.StockLocationDtos.CreateLocationRequest;
import com.abug.inventory.infrastructure.web.dto.StockLocationDtos.StockLocationResponse;
import com.abug.inventory.infrastructure.web.dto.StockLocationDtos.UpdateLocationRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/locations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class StockLocationController {
    private final StockLocationUseCase locationUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<StockLocationResponse> create(@Valid @RequestBody CreateLocationRequest request) {
        var location = locationUseCase.createLocation(new StockLocationUseCase.CreateLocationCommand(
                request.name(),
                request.address() != null ? request.address().toDomain() : null,
                request.isDefault()
        ));
        return ApiResponse.success(StockLocationResponse.from(location));
    }

    @PutMapping("/{id}")
    public ApiResponse<StockLocationResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateLocationRequest request
    ) {
        var location = locationUseCase.updateLocation(new StockLocationUseCase.UpdateLocationCommand(
                new StockLocationId(id),
                request.name(),
                request.address() != null ? request.address().toDomain() : null
        ));
        return ApiResponse.success(StockLocationResponse.from(location));
    }

    @PostMapping("/{id}/default")
    public ApiResponse<StockLocationResponse> setDefault(@PathVariable UUID id) {
        return ApiResponse.success(StockLocationResponse.from(
                locationUseCase.setDefaultLocation(new StockLocationId(id))));
    }

    @PostMapping("/{id}/activate")
    public ApiResponse<StockLocationResponse> activate(@PathVariable UUID id) {
        return ApiResponse.success(StockLocationResponse.from(
                locationUseCase.activateLocation(new StockLocationId(id))));
    }

    @PostMapping("/{id}/deactivate")
    public ApiResponse<StockLocationResponse> deactivate(@PathVariable UUID id) {
        return ApiResponse.success(StockLocationResponse.from(
                locationUseCase.deactivateLocation(new StockLocationId(id))));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        locationUseCase.deleteLocation(new StockLocationId(id));
    }

    @GetMapping("/{id}")
    public ApiResponse<StockLocationResponse> getById(@PathVariable UUID id) {
        return ApiResponse.success(StockLocationResponse.from(
                locationUseCase.getLocation(new StockLocationId(id))));
    }

    @GetMapping
    public ApiResponse<List<StockLocationResponse>> list(
            @RequestParam(defaultValue = "false") boolean activeOnly
    ) {
        return ApiResponse.success(locationUseCase.listLocations(activeOnly).stream()
                .map(StockLocationResponse::from).toList());
    }
}

