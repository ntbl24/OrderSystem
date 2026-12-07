package com.abug.cart.infrastructure.external.httpclient;

import com.abug.cart.application.port.out.ProductCatalogPort;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.common.response.ApiResponse;
import com.abug.cart.domain.valueobject.ProductId;
import com.abug.cart.domain.valueobject.VariantId;
import com.abug.cart.infrastructure.external.httpclient.dto.CatalogVariantResponse;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ProductCatalogAdapter implements ProductCatalogPort {
    private final ProductClient client;

    @Override
    public Optional<VariantSnapshot> findVariantById(VariantId variantId) {
        try {
            ApiResponse<CatalogVariantResponse> response = client.getVariantById(variantId.value());
            if (response == null || response.getData() == null) {
                return Optional.empty();
            }
            return Optional.of(toSnapshot(response.getData()));
        } catch (FeignException.NotFound ex) {
            return Optional.empty();
        } catch (FeignException ex) {
            throw new AppException(ErrorCode.CATALOG_UNAVAILABLE, "Catalog lookup failed: " + ex.status());
        }
    }

    @Override
    public Map<VariantId, VariantSnapshot> findVariantsByIds(Collection<VariantId> variantIds) {
        if (variantIds == null || variantIds.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = variantIds.stream().map(VariantId::value).distinct().toList();
        try {
            ApiResponse<List<CatalogVariantResponse>> response = client.getVariantsBulk(ids);
            if (response == null || response.getData() == null) {
                return Map.of();
            }
            Map<VariantId, VariantSnapshot> result = new LinkedHashMap<>();
            for (CatalogVariantResponse variant : response.getData()) {
                VariantSnapshot snapshot = toSnapshot(variant);
                result.put(snapshot.variantId(), snapshot);
            }
            return result;
        } catch (FeignException ex) {
            throw new AppException(ErrorCode.CATALOG_UNAVAILABLE, "Catalog bulk lookup failed: " + ex.status());
        }
    }

    private static VariantSnapshot toSnapshot(CatalogVariantResponse response) {
        long unitPrice = toSmallestUnit(response.price());
        String title = response.title() != null && !response.title().isBlank() ? response.title() : response.sku();
        return new VariantSnapshot(
                VariantId.of(response.id()),
                ProductId.of(response.productId()),
                title,
                response.sku(),
                null,
                Map.of(),
                unitPrice,
                response.active()
        );
    }

    private static long toSmallestUnit(BigDecimal price) {
        if (price == null) {
            return 0L;
        }
        try {
            return price.setScale(0, RoundingMode.UNNECESSARY).longValueExact();
        } catch (ArithmeticException ex) {
            throw new AppException(ErrorCode.PRODUCT_UNAVAILABLE, "Unsupported fractional price");
        }
    }
}
