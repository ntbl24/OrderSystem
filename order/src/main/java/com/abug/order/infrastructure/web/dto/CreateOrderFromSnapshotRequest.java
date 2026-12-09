package com.abug.order.infrastructure.web.dto;

import com.abug.order.application.port.in.PlaceOrderUseCase.CreateOrderFromSnapshotCommand;
import com.abug.order.application.port.in.PlaceOrderUseCase.SnapshotAddress;
import com.abug.order.application.port.in.PlaceOrderUseCase.SnapshotItem;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.domain.valueobject.CartId;
import com.abug.order.domain.valueobject.ProductId;
import com.abug.order.domain.valueobject.VariantId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CreateOrderFromSnapshotRequest(
        @NotNull(message = "Cart ID is required")
        UUID cartId,
        @NotBlank(message = "Idempotency key is required")
        String idempotencyKey,
        UUID userId,
        @Size(min = 3, max = 3, message = "Currency code must be 3 characters")
        String currencyCode,
        @NotEmpty(message = "Order items cannot be empty")
        @Valid
        List<Item> items,
        @NotNull(message = "Shipping address is required")
        @Valid
        Address shippingAddress,
        @Min(0)
        long discountTotal,
        @Min(0)
        long shippingTotal,
        @Min(0)
        long taxTotal,
        String paymentMethod,
        String notes
) {
    public record Item(
            @NotNull UUID productId,
            @NotNull UUID variantId,
            @NotBlank String productName,
            @NotBlank String sku,
            String thumbnail,
            Map<String, String> variantOptions,
            @Min(1) long unitPrice,
            @Min(1) @Max(100_000) int quantity
    ) {
        SnapshotItem toSnapshot() {
            return new SnapshotItem(
                    ProductId.of(productId),
                    VariantId.of(variantId),
                    productName,
                    sku,
                    thumbnail,
                    variantOptions,
                    unitPrice,
                    quantity
            );
        }
    }

    public record Address(
            @NotBlank String recipientName,
            @NotBlank String phone,
            @NotBlank String addressLine,
            String ward,
            String district,
            @NotBlank String province,
            @NotBlank @Size(min = 2, max = 2) String countryCode
    ) {
        SnapshotAddress toSnapshot() {
            return new SnapshotAddress(recipientName, phone, addressLine, ward, district, province, countryCode);
        }
    }

    public CreateOrderFromSnapshotCommand toCommand() {
        return new CreateOrderFromSnapshotCommand(
                CartId.of(cartId),
                idempotencyKey,
                userId == null ? null : UserId.of(userId),
                currencyCode,
                items.stream().map(Item::toSnapshot).toList(),
                shippingAddress.toSnapshot(),
                discountTotal,
                shippingTotal,
                taxTotal,
                paymentMethod,
                notes
        );
    }
}

