package com.abug.cart.application.usecase;

import com.abug.cart.application.port.out.ProductCatalogPort;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.model.CartItem;
import com.abug.cart.domain.valueobject.VariantId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CartPricingService {
    private final ProductCatalogPort catalog;

    public ProductCatalogPort.VariantSnapshot requireActiveVariant(VariantId variantId) {
        ProductCatalogPort.VariantSnapshot snapshot = catalog.findVariantById(variantId)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));
        validateSnapshot(snapshot);
        return snapshot;
    }

    public Map<VariantId, ProductCatalogPort.VariantSnapshot> fetchActiveVariants(Collection<VariantId> variantIds) {
        if (variantIds == null || variantIds.isEmpty()) {
            return Map.of();
        }
        Set<VariantId> uniqueIds = new LinkedHashSet<>(variantIds);
        Map<VariantId, ProductCatalogPort.VariantSnapshot> snapshots = catalog.findVariantsByIds(uniqueIds);
        for (VariantId id : uniqueIds) {
            ProductCatalogPort.VariantSnapshot snapshot = snapshots.get(id);
            if (snapshot == null) {
                throw new AppException(ErrorCode.PRODUCT_NOT_FOUND, "Variant not found: " + id);
            }
            validateSnapshot(snapshot);
        }
        return snapshots;
    }

    public void refresh(Cart cart) {
        if (cart.getItems().isEmpty()) {
            return;
        }
        Set<VariantId> variantIds = new LinkedHashSet<>();
        for (CartItem item : cart.getItems()) {
            variantIds.add(item.getVariantId());
        }
        Map<VariantId, ProductCatalogPort.VariantSnapshot> snapshots = fetchActiveVariants(variantIds);
        for (VariantId variantId : variantIds) {
            ProductCatalogPort.VariantSnapshot s = snapshots.get(variantId);
            cart.refreshItemSnapshot(
                    s.variantId(),
                    s.productId(),
                    s.title(),
                    s.sku(),
                    s.thumbnail(),
                    s.variantOptions(),
                    s.unitPrice()
            );
        }
    }

    private static void validateSnapshot(ProductCatalogPort.VariantSnapshot snapshot) {
        if (!snapshot.active()) {
            throw new AppException(ErrorCode.PRODUCT_UNAVAILABLE, "Variant is inactive: " + snapshot.variantId());
        }
        if (snapshot.unitPrice() <= 0) {
            throw new AppException(ErrorCode.PRODUCT_UNAVAILABLE, "Invalid price for variant: " + snapshot.variantId());
        }
    }
}
