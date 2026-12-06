package com.abug.fulfillment.infrastructure.web.controller;


import com.abug.fulfillment.common.response.ApiResponse;
import com.abug.fulfillment.domain.OrderId;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.abug.fulfillment.application.port.in.CreateFulfillmentUseCase;
import com.abug.fulfillment.application.port.in.FulfillmentCommandUseCase;
import com.abug.fulfillment.application.port.in.FulfillmentQueryUseCase;
import com.abug.fulfillment.application.port.in.UpdateFulfillmentUseCase;
import com.abug.fulfillment.domain.FulfillmentId;
import com.abug.fulfillment.domain.TrackingNumber;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/fulfillments")
@RequiredArgsConstructor
public class FulfillmentController {
    private final FulfillmentCommandUseCase fulfillmentCommandUseCase;
    private final CreateFulfillmentUseCase createFulfillmentUseCase;
    private final FulfillmentQueryUseCase fulfillmentQueryUseCase;
    private final UpdateFulfillmentUseCase updateFulfillmentUseCase;

    @PostMapping
    public ApiResponse<FulfillmentResponse> createFulfillment(@Valid @RequestBody FulfillmentRequest request) {
        return ApiResponse.success(FulfillmentResponse.from(createFulfillmentUseCase.createFulfillment(request.toCommand())));
    }

    @PutMapping("/{id}")
    public ApiResponse<FulfillmentResponse> updateFulfillment(
            @PathVariable String id,
            @Valid @RequestBody FulfillmentRequest request) {
        return ApiResponse.success(FulfillmentResponse.from(updateFulfillmentUseCase.updateFulfillment(FulfillmentId.of(id), request.toCommand())));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteFulfillment(@PathVariable String id) {
        fulfillmentCommandUseCase.deleteFulfillment(FulfillmentId.of(id));
        return ApiResponse.success(null);
    }

    @GetMapping("/{id}")
    public ApiResponse<FulfillmentResponse> getFulfillmentById(@PathVariable String id) {
        return ApiResponse.success(FulfillmentResponse.from(fulfillmentQueryUseCase.getFulfillmentById(FulfillmentId.of(id))));
    }

    @GetMapping("/order/{orderId}")
    public ApiResponse<FulfillmentResponse> getFulfillmentByOrderId(@PathVariable String orderId) {
        return ApiResponse.success(FulfillmentResponse.from(fulfillmentQueryUseCase.getFulfillmentByOrderId(OrderId.of(orderId))));
    }

    @GetMapping("/tracking/{trackingNumber}")
    public ApiResponse<FulfillmentResponse> getFulfillmentByTrackingNumber(@PathVariable String trackingNumber) {
        return ApiResponse.success((FulfillmentResponse.from(fulfillmentQueryUseCase.getFulfillmentByTrackingNumber(TrackingNumber.of(trackingNumber)))));
    }

    @PostMapping("/calculate-cost")
    public ApiResponse<FulfillmentResponse> calculateFulfillmentCost(@Valid @RequestBody FulfillmentRequest request) {
        return ApiResponse.success(FulfillmentResponse.from(fulfillmentCommandUseCase.calculateFulfillmentCost(request.toCommand())));
    }

    @PostMapping("/{id}/generate-label")
    public ApiResponse<FulfillmentResponse>generateFulfillmentLabel(@PathVariable String id) {
        return ApiResponse.success(FulfillmentResponse.from(fulfillmentCommandUseCase.generateFulfillmentLabel(FulfillmentId.of(id))));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<FulfillmentResponse> updateFulfillmentStatus(
            @PathVariable String id,
            @RequestParam String status) {
        return ApiResponse.success(FulfillmentResponse.from(updateFulfillmentUseCase.updateFulfillmentStatus(FulfillmentId.of(id), status)));
    }

    @PutMapping("/{id}/tracking")
    public ApiResponse<FulfillmentResponse> updateTrackingInfo(
            @PathVariable String id,
            @RequestParam String trackingNumber,
            @RequestParam String status) {
        return ApiResponse.success(FulfillmentResponse.from(updateFulfillmentUseCase.updateTrackingInfo(FulfillmentId.of(id), trackingNumber, status)));
    }
}
