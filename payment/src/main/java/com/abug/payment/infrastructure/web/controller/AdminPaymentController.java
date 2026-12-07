package com.abug.payment.infrastructure.web.controller;

import com.abug.payment.application.port.in.PaymentUseCase;
import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.common.response.ApiResponse;
import com.abug.payment.domain.valueobject.PaymentId;
import com.abug.payment.infrastructure.web.dto.PaymentResponse;
import com.abug.payment.infrastructure.web.dto.RefundPaymentRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/admin/payments")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminPaymentController {
    private final PaymentUseCase paymentUseCase;

    @PostMapping("/{id}/refund")
    public ApiResponse<PaymentResponse> refund(
            @PathVariable UUID id,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody RefundPaymentRequest request,
            Authentication authentication
    ) {
        String actor = authentication == null ? "admin" : authentication.getName();
        return ApiResponse.success(PaymentResponse.from(
                paymentUseCase.refund(PaymentId.of(id), request.amount(), request.reason(), actor, validKey(idempotencyKey))));
    }

    @PostMapping("/{id}/recheck")
    public ApiResponse<PaymentResponse> recheck(@PathVariable UUID id) {
        return ApiResponse.success(PaymentResponse.from(paymentUseCase.recheck(PaymentId.of(id))));
    }

    private static String validKey(String key) {
        if (key == null || key.isBlank() || key.length() > 128) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Invalid idempotency key");
        }
        return key.trim();
    }
}

