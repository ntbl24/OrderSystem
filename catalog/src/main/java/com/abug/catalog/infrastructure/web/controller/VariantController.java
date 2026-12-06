package com.abug.catalog.infrastructure.web.controller;

import com.abug.catalog.application.command.VariantCommand;
import com.abug.catalog.application.port.in.VariantUseCase;
import com.abug.catalog.common.response.ApiResponse;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.valueobject.VariantId;
import com.abug.catalog.infrastructure.web.dto.VariantRequest;
import com.abug.catalog.infrastructure.web.dto.VariantResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class VariantController {
    private final VariantUseCase variants;

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/products/{productId}/variants")
    public ApiResponse<VariantResponse> create(@PathVariable UUID productId,
                                               @Valid @RequestBody VariantRequest request) {
        return ApiResponse.success(VariantResponse.from(variants.create(ProductId.of(productId), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/variants/{id}")
    public ApiResponse<VariantResponse> update(@PathVariable UUID id,
                                               @Valid @RequestBody VariantRequest request) {
        return ApiResponse.success(VariantResponse.from(variants.update(VariantId.of(id), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/variants/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        variants.delete(VariantId.of(id));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/variants/{id}/archive")
    public ApiResponse<Void> archive(@PathVariable UUID id) {
        variants.archive(VariantId.of(id));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/variants/{id}")
    public ApiResponse<VariantResponse> detail(@PathVariable UUID id) {
        return ApiResponse.success(VariantResponse.from(variants.get(VariantId.of(id))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/variants")
    public ApiResponse<List<VariantResponse>> list(@RequestParam UUID productId) {
        return ApiResponse.success(variants.listByProduct(ProductId.of(productId)).stream()
                .map(VariantResponse::from).toList());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/variants/sku/{sku}")
    public ApiResponse<VariantResponse> bySku(@PathVariable String sku) {
        return ApiResponse.success(VariantResponse.from(variants.getBySku(Sku.of(sku))));
    }

    @PreAuthorize("hasAuthority('catalog:read')")
    @PostMapping("/internal/variants/bulk")
    public ApiResponse<List<VariantResponse>> bulk(@RequestBody List<UUID> ids) {
        List<VariantId> variantIds = ids == null ? List.of() : ids.stream().map(VariantId::of).toList();
        return ApiResponse.success(variants.getBulk(variantIds).stream().map(VariantResponse::from).toList());
    }

    @PreAuthorize("hasAuthority('catalog:read')")
    @GetMapping("/internal/variants/{id}")
    public ApiResponse<VariantResponse> internalDetail(@PathVariable UUID id) {
        return ApiResponse.success(VariantResponse.from(variants.get(VariantId.of(id))));
    }

    private static VariantCommand command(VariantRequest request) {
        return new VariantCommand(request.sku(), request.barcode(), request.title(), request.price(),
                request.weight(), request.dimensions(), request.material(), request.position(),
                request.optionValueIds());
    }
}
