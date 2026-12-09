package com.abug.fulfillment.infrastructure.web.controller;

import com.abug.fulfillment.application.usecase.ShippingConfigService;
import com.abug.fulfillment.common.response.ApiResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.CreateShippingOptionRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.CreateShippingRateRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.FulfillmentProviderResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ShippingOptionResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ShippingRateResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.UpdateShippingOptionRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.UpdateShippingRateRequest;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN') or hasAuthority('fulfillment:admin')")
public class AdminShippingConfigController {

    private final ShippingConfigService shippingConfigService;

    @PostMapping("/shipping-options")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ShippingOptionResponse> createOption(@Valid @RequestBody CreateShippingOptionRequest request) {
        return ApiResponse.success(shippingConfigService.createOption(request));
    }

    @PutMapping("/shipping-options/{id}")
    public ApiResponse<ShippingOptionResponse> updateOption(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateShippingOptionRequest request) {
        return ApiResponse.success(shippingConfigService.updateOption(id, request));
    }

    @GetMapping("/shipping-options")
    public ApiResponse<List<ShippingOptionResponse>> listOptions() {
        return ApiResponse.success(shippingConfigService.listOptions());
    }

    @GetMapping("/shipping-options/{id}")
    public ApiResponse<ShippingOptionResponse> getOption(@PathVariable UUID id) {
        return ApiResponse.success(shippingConfigService.getOption(id));
    }

    @PostMapping("/shipping-options/{id}/rates")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ShippingRateResponse> createRate(
            @PathVariable UUID id,
            @Valid @RequestBody CreateShippingRateRequest request) {
        return ApiResponse.success(shippingConfigService.createRate(id, request));
    }

    @PutMapping("/shipping-options/{id}/rates/{rateId}")
    public ApiResponse<ShippingRateResponse> updateRate(
            @PathVariable UUID id,
            @PathVariable UUID rateId,
            @Valid @RequestBody UpdateShippingRateRequest request) {
        return ApiResponse.success(shippingConfigService.updateRate(id, rateId, request));
    }

    @GetMapping("/shipping-options/{id}/rates")
    public ApiResponse<List<ShippingRateResponse>> listRates(@PathVariable UUID id) {
        return ApiResponse.success(shippingConfigService.listRates(id));
    }

    @GetMapping("/fulfillment-providers")
    public ApiResponse<List<FulfillmentProviderResponse>> listProviders() {
        return ApiResponse.success(shippingConfigService.listProviders());
    }
}

