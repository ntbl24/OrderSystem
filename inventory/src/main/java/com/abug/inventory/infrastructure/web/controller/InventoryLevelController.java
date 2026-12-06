package com.abug.inventory.infrastructure.web.controller;

import com.abug.inventory.application.port.in.InventoryAdjustmentUseCase;
import com.abug.inventory.application.port.in.InventoryLevelUseCase;
import com.abug.inventory.common.response.ApiResponse;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import com.abug.inventory.infrastructure.web.dto.InventoryLevelDtos.ActivateLevelRequest;
import com.abug.inventory.infrastructure.web.dto.InventoryLevelDtos.DamageOrLossRequest;
import com.abug.inventory.infrastructure.web.dto.InventoryLevelDtos.InventoryAdjustmentResponse;
import com.abug.inventory.infrastructure.web.dto.InventoryLevelDtos.InventoryLevelResponse;
import com.abug.inventory.infrastructure.web.dto.InventoryLevelDtos.ReceiveStockRequest;
import com.abug.inventory.infrastructure.web.dto.InventoryLevelDtos.StockCountRequest;
import com.abug.inventory.infrastructure.web.dto.InventoryLevelDtos.UpdateIncomingRequest;
import com.abug.inventory.infrastructure.web.dto.InventoryLevelDtos.UpdateThresholdRequest;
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
@RequestMapping("/levels")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class InventoryLevelController {
    private final InventoryLevelUseCase levelUseCase;
    private final InventoryAdjustmentUseCase adjustmentUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<InventoryLevelResponse> activate(@Valid @RequestBody ActivateLevelRequest request) {
        var level = levelUseCase.activateLevel(new InventoryLevelUseCase.ActivateLevelCommand(
                new InventoryItemId(request.inventoryItemId()),
                new StockLocationId(request.locationId()),
                request.initialStockedQuantity(),
                request.incomingQuantity(),
                request.lowStockThreshold(),
                request.note()
        ));
        return ApiResponse.success(InventoryLevelResponse.from(level));
    }

    @PostMapping("/{itemId}/receive")
    public ApiResponse<InventoryLevelResponse> receiveStock(
            @PathVariable UUID itemId,
            @Valid @RequestBody ReceiveStockRequest request
    ) {
        var level = adjustmentUseCase.receiveStock(new InventoryAdjustmentUseCase.ReceiveStockCommand(
                new InventoryItemId(itemId),
                new StockLocationId(request.locationId()),
                request.quantity(),
                request.referenceId(),
                request.note()
        ));
        return ApiResponse.success(InventoryLevelResponse.from(level));
    }

    @PostMapping("/{itemId}/stock-count")
    public ApiResponse<InventoryLevelResponse> recordStockCount(
            @PathVariable UUID itemId,
            @Valid @RequestBody StockCountRequest request
    ) {
        var level = adjustmentUseCase.recordStockCount(new InventoryAdjustmentUseCase.StockCountCommand(
                new InventoryItemId(itemId),
                new StockLocationId(request.locationId()),
                request.countedStockedQuantity(),
                request.referenceId(),
                request.note()
        ));
        return ApiResponse.success(InventoryLevelResponse.from(level));
    }

    @PostMapping("/{itemId}/damage-loss")
    public ApiResponse<InventoryLevelResponse> recordDamageOrLoss(
            @PathVariable UUID itemId,
            @Valid @RequestBody DamageOrLossRequest request
    ) {
        var level = adjustmentUseCase.recordDamageOrLoss(new InventoryAdjustmentUseCase.DamageOrLossCommand(
                new InventoryItemId(itemId),
                new StockLocationId(request.locationId()),
                request.quantity(),
                request.reason(),
                request.referenceId(),
                request.note()
        ));
        return ApiResponse.success(InventoryLevelResponse.from(level));
    }

    @PutMapping("/{itemId}/incoming")
    public ApiResponse<InventoryLevelResponse> updateIncoming(
            @PathVariable UUID itemId,
            @Valid @RequestBody UpdateIncomingRequest request
    ) {
        var level = adjustmentUseCase.updateIncomingQuantity(new InventoryAdjustmentUseCase.UpdateIncomingCommand(
                new InventoryItemId(itemId),
                new StockLocationId(request.locationId()),
                request.incomingQuantity(),
                request.referenceId(),
                request.note()
        ));
        return ApiResponse.success(InventoryLevelResponse.from(level));
    }

    @PutMapping("/{itemId}/threshold")
    public ApiResponse<InventoryLevelResponse> updateThreshold(
            @PathVariable UUID itemId,
            @Valid @RequestBody UpdateThresholdRequest request
    ) {
        var level = adjustmentUseCase.updateLowStockThreshold(new InventoryAdjustmentUseCase.UpdateThresholdCommand(
                new InventoryItemId(itemId),
                new StockLocationId(request.locationId()),
                request.lowStockThreshold()
        ));
        return ApiResponse.success(InventoryLevelResponse.from(level));
    }

    @GetMapping("/item/{itemId}")
    public ApiResponse<List<InventoryLevelResponse>> listByItem(@PathVariable UUID itemId) {
        return ApiResponse.success(levelUseCase.listByItem(new InventoryItemId(itemId)).stream()
                .map(InventoryLevelResponse::from).toList());
    }

    @GetMapping("/location/{locationId}")
    public ApiResponse<List<InventoryLevelResponse>> listByLocation(@PathVariable UUID locationId) {
        return ApiResponse.success(levelUseCase.listByLocation(new StockLocationId(locationId)).stream()
                .map(InventoryLevelResponse::from).toList());
    }

    @GetMapping("/{itemId}/adjustments")
    public ApiResponse<List<InventoryAdjustmentResponse>> listAdjustments(
            @PathVariable UUID itemId,
            @RequestParam(required = false) UUID locationId
    ) {
        return ApiResponse.success(adjustmentUseCase.listAdjustments(
                new InventoryItemId(itemId),
                locationId != null ? new StockLocationId(locationId) : null
        ).stream().map(InventoryAdjustmentResponse::from).toList());
    }
}

