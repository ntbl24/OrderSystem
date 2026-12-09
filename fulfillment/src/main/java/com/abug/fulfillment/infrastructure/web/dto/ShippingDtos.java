package com.abug.fulfillment.infrastructure.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ShippingDtos {

    private ShippingDtos() {
    }

    public record CreateShippingOptionRequest(
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 150) String name,
            @Size(max = 500) String description,
            @NotBlank @Size(max = 64) String providerId,
            String deliveryType,
            String priceType,
            Boolean enabled,
            @Min(0) Integer estimatedDaysMin,
            @Min(0) Integer estimatedDaysMax,
            String metadata
    ) {
    }

    public record UpdateShippingOptionRequest(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 500) String description,
            @NotBlank @Size(max = 64) String providerId,
            Boolean enabled,
            @Min(0) Integer estimatedDaysMin,
            @Min(0) Integer estimatedDaysMax,
            String metadata
    ) {
    }

    public record ShippingOptionResponse(
            UUID id,
            String code,
            String name,
            String description,
            String providerId,
            String deliveryType,
            String priceType,
            boolean enabled,
            Integer estimatedDaysMin,
            Integer estimatedDaysMax,
            String metadata,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record CreateShippingRateRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z]{2,8}$") String countryCode,
            @Size(max = 64) String provinceCode,
            UUID originLocationId,
            @Min(0) long amount,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currencyCode,
            @Min(0) Long minOrderAmount,
            @Min(0) Long maxOrderAmount,
            Boolean enabled
    ) {
    }

    public record UpdateShippingRateRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z]{2,8}$") String countryCode,
            @Size(max = 64) String provinceCode,
            UUID originLocationId,
            @Min(0) long amount,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currencyCode,
            @Min(0) Long minOrderAmount,
            @Min(0) Long maxOrderAmount,
            Boolean enabled
    ) {
    }

    public record ShippingRateResponse(
            UUID id,
            UUID shippingOptionId,
            String countryCode,
            String provinceCode,
            UUID originLocationId,
            long amount,
            String currencyCode,
            Long minOrderAmount,
            Long maxOrderAmount,
            boolean enabled,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record FulfillmentProviderResponse(
            String id,
            String name,
            boolean enabled,
            String capabilities,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record DestinationAddressInput(
            @NotBlank String countryCode,
            String provinceCode,
            String district,
            String ward
    ) {
    }

    public record ItemSummaryInput(
            @NotNull UUID variantId,
            UUID productId,
            @Min(1) int quantity
    ) {
    }

    public record ResolveShippingOptionsRequest(
            @NotNull @Valid DestinationAddressInput destination,
            @Min(0) long subtotal,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currencyCode,
            List<@Valid ItemSummaryInput> items
    ) {
    }

    public record ValidateShippingOptionRequest(
            @NotNull @Valid DestinationAddressInput destination,
            @Min(0) long subtotal,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currencyCode,
            Long expectedAmount
    ) {
    }

    public record ResolvedShippingOptionResponse(
            UUID shippingOptionId,
            String code,
            String name,
            String providerId,
            long amount,
            String currencyCode,
            Integer estimatedDaysMin,
            Integer estimatedDaysMax,
            UUID originLocationId,
            String metadata
    ) {
    }
}

