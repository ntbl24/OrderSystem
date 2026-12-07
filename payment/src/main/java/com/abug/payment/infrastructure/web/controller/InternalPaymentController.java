package com.abug.payment.infrastructure.web.controller;

import com.abug.payment.application.port.in.PaymentUseCase;
import com.abug.payment.application.port.in.PaymentUseCase.CreatePaymentCommand;
import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.common.response.ApiResponse;
import com.abug.payment.domain.valueobject.OrderId;
import com.abug.payment.domain.valueobject.PaymentId;
import com.abug.payment.domain.valueobject.UserId;
import com.abug.payment.infrastructure.web.dto.CapturePaymentRequest;
import com.abug.payment.infrastructure.web.dto.CreatePaymentRequest;
import com.abug.payment.infrastructure.web.dto.PaymentResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/internal/payments")
@PreAuthorize("hasAuthority('payment:internal')")
@RequiredArgsConstructor
public class InternalPaymentController {
    private final PaymentUseCase paymentUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PaymentResponse> create(
            @Valid @RequestBody CreatePaymentRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            HttpServletRequest http
    ) {
        return ApiResponse.success(PaymentResponse.from(paymentUseCase.createPaymentAndInitiate(
                new CreatePaymentCommand(
                        OrderId.of(request.orderId()),
                        request.userId() == null ? null : UserId.of(request.userId()),
                        request.amount(),
                        request.currencyCode(),
                        request.provider(),
                        validKey(idempotencyKey),
                        http.getRemoteAddr(),
                        null
                )
        )));
    }

    @PostMapping("/{id}/authorize")
    public ApiResponse<PaymentResponse> authorize(
            @PathVariable UUID id,
            @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        return ApiResponse.success(PaymentResponse.from(
                paymentUseCase.authorize(PaymentId.of(id), validKey(idempotencyKey))));
    }

    @PostMapping("/{id}/capture")
    public ApiResponse<PaymentResponse> capture(
            @PathVariable UUID id,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody(required = false) CapturePaymentRequest request
    ) {
        long amount = request == null ? 0L : request.amount();
        return ApiResponse.success(PaymentResponse.from(
                paymentUseCase.capture(PaymentId.of(id), amount, validKey(idempotencyKey))));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<PaymentResponse> cancel(
            @PathVariable UUID id,
            @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        return ApiResponse.success(PaymentResponse.from(
                paymentUseCase.cancel(PaymentId.of(id), validKey(idempotencyKey))));
    }

    private static String validKey(String key) {
        if (key == null || key.isBlank() || key.length() > 128) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Invalid idempotency key");
        }
        return key.trim();
    }
}

