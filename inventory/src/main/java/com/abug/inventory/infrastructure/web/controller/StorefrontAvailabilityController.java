package com.abug.inventory.infrastructure.web.controller;

import com.abug.inventory.application.port.in.AvailabilityQueryUseCase;
import com.abug.inventory.common.response.ApiResponse;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.domain.valueobject.VariantId;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/storefront/availability")
@RequiredArgsConstructor
public class StorefrontAvailabilityController {
    private final AvailabilityQueryUseCase availabilityQueryUseCase;

    @GetMapping("/{variantId}")
    public ApiResponse<AvailabilityQueryUseCase.AvailabilitySummary> checkVariant(
            @PathVariable UUID variantId,
            @RequestParam(required = false) UUID locationId
    ) {
        return ApiResponse.success(availabilityQueryUseCase.checkVariantAvailability(
                new VariantId(variantId),
                locationId != null ? new StockLocationId(locationId) : null
        ));
    }

    @GetMapping
    public ApiResponse<List<AvailabilityQueryUseCase.AvailabilitySummary>> checkVariants(
            @RequestParam List<UUID> variantIds,
            @RequestParam(required = false) UUID locationId
    ) {
        return ApiResponse.success(availabilityQueryUseCase.checkVariantsAvailability(
                variantIds.stream().map(VariantId::new).toList(),
                locationId != null ? new StockLocationId(locationId) : null
        ));
    }
}

