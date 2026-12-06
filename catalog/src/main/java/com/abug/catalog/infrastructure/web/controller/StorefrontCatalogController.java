package com.abug.catalog.infrastructure.web.controller;

import com.abug.catalog.application.port.in.StorefrontCatalogQueryUseCase;
import com.abug.catalog.common.response.ApiResponse;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.infrastructure.web.dto.ProductDetailResponse;
import com.abug.catalog.infrastructure.web.dto.ProductResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/storefront")
@RequiredArgsConstructor
public class StorefrontCatalogController {
    private final StorefrontCatalogQueryUseCase catalog;

    @GetMapping("/products")
    public ApiResponse<Page<ProductResponse>> browse(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID categoryId,
            Pageable pageable) {
        CategoryId targetCategory = categoryId == null ? null : CategoryId.of(categoryId);
        return ApiResponse.success(
                catalog.browse(q, targetCategory, PageableSupport.productPageable(pageable))
                        .map(ProductResponse::from));
    }

    @GetMapping("/products/{handle}")
    public ApiResponse<ProductDetailResponse> detail(@PathVariable String handle) {
        return ApiResponse.success(ProductDetailResponse.from(catalog.detailByHandle(Handle.of(handle))));
    }
}
