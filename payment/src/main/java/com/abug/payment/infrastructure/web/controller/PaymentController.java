package com.abug.payment.infrastructure.web.controller;

import com.abug.payment.application.port.in.PaymentUseCase;
import com.abug.payment.common.response.ApiResponse;
import com.abug.payment.domain.valueobject.PaymentId;
import com.abug.payment.infrastructure.web.dto.PaymentResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentUseCase paymentUseCase;

    @GetMapping("/{id}")
    public ApiResponse<PaymentResponse> get(@PathVariable UUID id) {
        return ApiResponse.success(PaymentResponse.from(paymentUseCase.getForBuyer(PaymentId.of(id))));
    }
}
