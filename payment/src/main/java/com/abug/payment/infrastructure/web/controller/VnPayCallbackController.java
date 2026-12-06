package com.abug.payment.infrastructure.web.controller;

import com.abug.payment.application.port.in.PaymentWebhookUseCase;
import com.abug.payment.application.port.in.PaymentWebhookUseCase.ReturnView;
import com.abug.payment.application.port.in.PaymentWebhookUseCase.WebhookAck;
import com.abug.payment.application.port.out.PaymentProvider.WebhookRequest;
import com.abug.payment.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class VnPayCallbackController {
    private final PaymentWebhookUseCase webhookUseCase;

    @PostMapping("/webhooks/{provider}")
    public WebhookAck webhook(
            @PathVariable String provider,
            @RequestParam Map<String, String> params,
            @RequestBody(required = false) String rawBody,
            @RequestHeader Map<String, String> headers
    ) {
        return webhookUseCase.handleWebhook(provider, new WebhookRequest(params, rawBody, headers));
    }

    @GetMapping("/vnpay/ipn")
    public WebhookAck vnpayIpn(@RequestParam MultiValueMap<String, String> params) {
        return webhookUseCase.handleWebhook("vnpay", new WebhookRequest(params.toSingleValueMap(), null, Map.of()));
    }

    @GetMapping({"/vnpay/return", "/callback/vnpay"})
    public ApiResponse<ReturnView> vnpayReturn(@RequestParam MultiValueMap<String, String> params) {
        return ApiResponse.success(webhookUseCase.returnView("vnpay", new WebhookRequest(params.toSingleValueMap(), null, Map.of())));
    }
}
