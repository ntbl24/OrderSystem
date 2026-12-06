package com.abug.catalog.infrastructure.web.controller;

import com.abug.catalog.application.command.ProductCommand;
import com.abug.catalog.application.port.in.ProductUseCase;
import com.abug.catalog.common.response.ApiResponse;
import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.infrastructure.web.dto.ProductDetailResponse;
import com.abug.catalog.infrastructure.web.dto.ProductRequest;
import com.abug.catalog.infrastructure.web.dto.ProductResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ProductController {
    private final ProductUseCase products;

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/products")
    public ApiResponse<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        return ApiResponse.success(ProductResponse.from(products.create(command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/products/{id}")
    public ApiResponse<ProductResponse> update(@PathVariable UUID id,
                                               @Valid @RequestBody ProductRequest request) {
        return ApiResponse.success(ProductResponse.from(products.update(ProductId.of(id), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/products/{id}")
    public ApiResponse<ProductDetailResponse> detail(@PathVariable UUID id) {
        return ApiResponse.success(ProductDetailResponse.from(products.getAdminDetail(ProductId.of(id))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/products")
    public ApiResponse<Page<ProductResponse>> list(
            @RequestParam(required = false) ProductStatus status, Pageable pageable) {
        return ApiResponse.success(
                products.list(status, PageableSupport.productPageable(pageable)).map(ProductResponse::from));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/products/{id}/publish")
    public ApiResponse<Void> publish(@PathVariable UUID id) {
        products.publish(ProductId.of(id));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/products/{id}/unpublish")
    public ApiResponse<Void> unpublish(@PathVariable UUID id) {
        products.unpublish(ProductId.of(id));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/products/{id}/archive")
    public ApiResponse<Void> archive(@PathVariable UUID id) {
        products.archive(ProductId.of(id));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/products/{id}/restore")
    public ApiResponse<Void> restore(@PathVariable UUID id) {
        products.restore(ProductId.of(id));
        return ApiResponse.success(null);
    }

    private static ProductCommand command(ProductRequest request) {
        return new ProductCommand(request.title(), request.handle(), request.subtitle(),
                request.description(), request.brand());
    }
}
