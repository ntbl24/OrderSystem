package com.abug.catalog.infrastructure.web.controller;

import com.abug.catalog.application.command.OptionCommand;
import com.abug.catalog.application.command.OptionValueCommand;
import com.abug.catalog.application.port.in.OptionUseCase;
import com.abug.catalog.common.response.ApiResponse;
import com.abug.catalog.domain.valueobject.OptionId;
import com.abug.catalog.domain.valueobject.OptionValueId;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.infrastructure.web.dto.OptionRequest;
import com.abug.catalog.infrastructure.web.dto.OptionResponse;
import com.abug.catalog.infrastructure.web.dto.OptionValueRequest;
import com.abug.catalog.infrastructure.web.dto.OptionValueResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class OptionController {
    private final OptionUseCase options;

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/products/{productId}/options")
    public ApiResponse<OptionResponse> create(@PathVariable UUID productId,
                                              @Valid @RequestBody OptionRequest request) {
        return ApiResponse.success(OptionResponse.from(options.create(ProductId.of(productId), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/options/{id}")
    public ApiResponse<OptionResponse> update(@PathVariable UUID id,
                                              @Valid @RequestBody OptionRequest request) {
        return ApiResponse.success(OptionResponse.from(options.update(OptionId.of(id), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/options/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        options.delete(OptionId.of(id));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/products/{productId}/options")
    public ApiResponse<List<OptionResponse>> list(@PathVariable UUID productId) {
        return ApiResponse.success(options.list(ProductId.of(productId)).stream().map(OptionResponse::from).toList());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/options/{optionId}/values")
    public ApiResponse<OptionValueResponse> addValue(@PathVariable UUID optionId,
                                                     @Valid @RequestBody OptionValueRequest request) {
        return ApiResponse.success(
                OptionValueResponse.from(options.addValue(OptionId.of(optionId), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/option-values/{id}")
    public ApiResponse<OptionValueResponse> updateValue(@PathVariable UUID id,
                                                        @Valid @RequestBody OptionValueRequest request) {
        return ApiResponse.success(
                OptionValueResponse.from(options.updateValue(OptionValueId.of(id), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/option-values/{id}")
    public ApiResponse<Void> removeValue(@PathVariable UUID id) {
        options.removeValue(OptionValueId.of(id));
        return ApiResponse.success(null);
    }

    private static OptionCommand command(OptionRequest request) {
        return new OptionCommand(request.name(), request.position());
    }

    private static OptionValueCommand command(OptionValueRequest request) {
        return new OptionValueCommand(request.value(), request.position());
    }
}
