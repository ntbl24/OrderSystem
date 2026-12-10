package com.abug.fulfillment.infrastructure.web.controller;

import com.abug.fulfillment.application.usecase.ShippingConfigService;
import com.abug.fulfillment.common.response.ApiResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ResolveShippingOptionsRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ResolvedShippingOptionResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ValidateShippingOptionRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/internal/shipping-options")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('fulfillment:internal', 'ROLE_ADMIN', 'ROLE_INTERNAL')")
public class InternalShippingOptionController {

    private final ShippingConfigService shippingConfigService;

    @PostMapping("/resolve")
    public ApiResponse<List<ResolvedShippingOptionResponse>> resolve(
            @Valid @RequestBody ResolveShippingOptionsRequest request) {
        return ApiResponse.success(shippingConfigService.resolveOptions(request));
    }

    @PostMapping("/{id}/validate")
    public ApiResponse<ResolvedShippingOptionResponse> validate(
            @PathVariable UUID id,
            @Valid @RequestBody ValidateShippingOptionRequest request) {
        return ApiResponse.success(shippingConfigService.validateOption(id, request));
    }
}

