package com.abug.fulfillment.infrastructure.web.controller;

import com.abug.fulfillment.application.usecase.FulfillmentLifecycleService;
import com.abug.fulfillment.application.usecase.FulfillmentOrderService;
import com.abug.fulfillment.common.response.ApiResponse;
import com.abug.fulfillment.domain.model.FulfillmentOrderStatus;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.CancelRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.CreateHoldRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.DeliveryOutcomeRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentHoldResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentOrderDetailResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentOrderSummaryResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.FulfillmentResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.PackFulfillmentRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.ReleaseHoldRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.ShipFulfillmentRequest;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.UpdateTrackingRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF') or hasAnyAuthority('fulfillment:admin', 'fulfillment:write')")
public class AdminFulfillmentController {

    private final FulfillmentOrderService fulfillmentOrderService;
    private final FulfillmentLifecycleService lifecycleService;

    @GetMapping("/fulfillment-orders")
    public ApiResponse<Page<FulfillmentOrderSummaryResponse>> listFulfillmentOrders(
            @RequestParam(required = false) FulfillmentOrderStatus status,
            @RequestParam(required = false) UUID locationId,
            Pageable pageable) {
        return ApiResponse.success(fulfillmentOrderService.list(status, locationId, pageable));
    }

    @GetMapping("/fulfillment-orders/{id}")
    public ApiResponse<FulfillmentOrderDetailResponse> getFulfillmentOrder(@PathVariable UUID id) {
        return ApiResponse.success(fulfillmentOrderService.getDetail(id));
    }

    @PostMapping("/fulfillment-orders/{id}/holds")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FulfillmentHoldResponse> createHold(
            @PathVariable UUID id,
            @Valid @RequestBody CreateHoldRequest request) {
        return ApiResponse.success(fulfillmentOrderService.createHold(id, request));
    }

    @PostMapping("/fulfillment-orders/{id}/holds/{holdId}/release")
    public ApiResponse<FulfillmentHoldResponse> releaseHold(
            @PathVariable UUID id,
            @PathVariable UUID holdId,
            @RequestBody(required = false) ReleaseHoldRequest request) {
        return ApiResponse.success(fulfillmentOrderService.releaseHold(id, holdId, request));
    }

    @PostMapping("/fulfillment-orders/{id}/cancel")
    public ApiResponse<FulfillmentOrderDetailResponse> cancelFulfillmentOrder(
            @PathVariable UUID id,
            @RequestBody(required = false) CancelRequest request) {
        return ApiResponse.success(fulfillmentOrderService.cancelFulfillmentOrder(id, request));
    }

    @PostMapping("/fulfillment-orders/{id}/fulfillments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FulfillmentResponse> packFulfillment(
            @PathVariable UUID id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody PackFulfillmentRequest request) {
        return ApiResponse.success(lifecycleService.pack(id, request, idempotencyKey));
    }

    @PatchMapping("/fulfillments/{id}/tracking")
    public ApiResponse<FulfillmentResponse> updateTracking(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTrackingRequest request) {
        return ApiResponse.success(lifecycleService.updateTracking(id, request));
    }

    @PostMapping("/fulfillments/{id}/ship")
    public ApiResponse<FulfillmentResponse> shipFulfillment(
            @PathVariable UUID id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) ShipFulfillmentRequest request) {
        return ApiResponse.success(lifecycleService.ship(id, request, idempotencyKey));
    }

    @PostMapping("/fulfillments/{id}/deliver")
    public ApiResponse<FulfillmentResponse> markDelivered(
            @PathVariable UUID id,
            @RequestBody(required = false) DeliveryOutcomeRequest request) {
        return ApiResponse.success(lifecycleService.deliver(id, request));
    }

    @PostMapping("/fulfillments/{id}/delivery-failed")
    public ApiResponse<FulfillmentResponse> markDeliveryFailed(
            @PathVariable UUID id,
            @RequestBody(required = false) DeliveryOutcomeRequest request) {
        return ApiResponse.success(lifecycleService.markDeliveryFailed(id, request));
    }

    @PostMapping("/fulfillments/{id}/cancel")
    public ApiResponse<FulfillmentResponse> cancelFulfillment(
            @PathVariable UUID id,
            @RequestBody(required = false) CancelRequest request) {
        return ApiResponse.success(lifecycleService.cancelFulfillment(id, request));
    }
}

