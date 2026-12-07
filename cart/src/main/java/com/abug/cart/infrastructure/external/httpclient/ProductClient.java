package com.abug.cart.infrastructure.external.httpclient;

import com.abug.cart.common.response.ApiResponse;
import com.abug.cart.infrastructure.configuration.AuthenticationRequestInterceptor;
import com.abug.cart.infrastructure.external.httpclient.dto.CatalogVariantResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.UUID;

@FeignClient(
        name = "catalog-service",
        url = "${app.services.catalog.url}",
        configuration = {AuthenticationRequestInterceptor.class}
)
public interface ProductClient {
    @GetMapping("/internal/variants/{id}")
    ApiResponse<CatalogVariantResponse> getVariantById(@PathVariable("id") UUID id);

    @PostMapping("/internal/variants/bulk")
    ApiResponse<List<CatalogVariantResponse>> getVariantsBulk(@RequestBody List<UUID> ids);
}
