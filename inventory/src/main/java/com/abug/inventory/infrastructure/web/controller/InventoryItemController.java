package com.abug.inventory.infrastructure.web.controller;

import com.abug.inventory.application.port.in.AvailabilityQueryUseCase;
import com.abug.inventory.application.port.in.InventoryItemUseCase;
import com.abug.inventory.common.response.ApiResponse;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.UnitOfMeasure;
import com.abug.inventory.domain.valueobject.VariantId;
import com.abug.inventory.infrastructure.web.dto.InventoryItemDtos.CreateItemRequest;
import com.abug.inventory.infrastructure.web.dto.InventoryItemDtos.InventoryItemResponse;
import com.abug.inventory.infrastructure.web.dto.InventoryItemDtos.LinkVariantRequest;
import com.abug.inventory.infrastructure.web.dto.InventoryItemDtos.SyncCatalogRequest;
import com.abug.inventory.infrastructure.web.dto.InventoryItemDtos.VariantLinkResponse;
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
@RequestMapping("/items")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class InventoryItemController {
    private final InventoryItemUseCase itemUseCase;
    private final AvailabilityQueryUseCase availabilityQueryUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<InventoryItemResponse> create(@Valid @RequestBody CreateItemRequest request) {
        var item = itemUseCase.createItem(new InventoryItemUseCase.CreateItemCommand(
                request.sku(),
                request.title(),
                request.requiresShipping(),
                request.unitOfMeasure() != null ? request.unitOfMeasure() : UnitOfMeasure.EACH,
                request.variantId() != null ? new VariantId(request.variantId()) : null,
                request.requiredQuantity()
        ));
        return ApiResponse.success(InventoryItemResponse.from(item));
    }

    @PostMapping("/{id}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<VariantLinkResponse> linkVariant(
            @PathVariable UUID id,
            @Valid @RequestBody LinkVariantRequest request
    ) {
        var link = itemUseCase.linkVariant(new InventoryItemUseCase.LinkVariantCommand(
                new VariantId(request.variantId()),
                new InventoryItemId(id),
                request.requiredQuantity()
        ));
        return ApiResponse.success(VariantLinkResponse.from(link));
    }

    @PutMapping("/{id}/catalog-sync")
    public ApiResponse<InventoryItemResponse> syncFromCatalog(
            @PathVariable UUID id,
            @Valid @RequestBody SyncCatalogRequest request
    ) {
        var item = itemUseCase.syncFromCatalog(new InventoryItemUseCase.SyncFromCatalogCommand(
                new InventoryItemId(id),
                request.sku(),
                request.title()
        ));
        return ApiResponse.success(InventoryItemResponse.from(item));
    }

    @GetMapping("/{id}")
    public ApiResponse<InventoryItemResponse> getById(@PathVariable UUID id) {
        return ApiResponse.success(InventoryItemResponse.from(itemUseCase.getItem(new InventoryItemId(id))));
    }

    @GetMapping("/{id}/stock")
    public ApiResponse<AvailabilityQueryUseCase.ItemStockView> getStock(@PathVariable UUID id) {
        return ApiResponse.success(availabilityQueryUseCase.getItemStock(new InventoryItemId(id)));
    }

    @GetMapping("/by-sku")
    public ApiResponse<AvailabilityQueryUseCase.ItemStockView> getStockBySku(@RequestParam String sku) {
        return ApiResponse.success(availabilityQueryUseCase.getItemStockBySku(sku));
    }

    @GetMapping
    public ApiResponse<List<InventoryItemResponse>> list() {
        return ApiResponse.success(itemUseCase.listItems().stream().map(InventoryItemResponse::from).toList());
    }
}

