package com.abug.order.infrastructure.web.controller;

import com.abug.order.application.port.in.CheckoutUseCase;
import com.abug.order.common.response.ApiResponse;
import com.abug.order.infrastructure.web.dto.CheckoutResponse;
import com.abug.order.infrastructure.web.dto.StartCheckoutRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/checkout")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class CheckoutController {
    private final CheckoutUseCase checkout;

    @PostMapping
    public ResponseEntity<ApiResponse<CheckoutResponse>> start(
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody StartCheckoutRequest request
    ) {
        var result = checkout.checkout(key, request.toCommand());
        return ResponseEntity.accepted().body(ApiResponse.success(CheckoutResponse.from(result)));
    }

    @GetMapping("/{id}")
    public ApiResponse<CheckoutResponse> get(@PathVariable UUID id) {
        return ApiResponse.success(CheckoutResponse.from(checkout.get(id)));
    }
}
