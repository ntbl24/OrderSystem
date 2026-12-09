package com.abug.fulfillment.infrastructure.web.controller;

import com.abug.fulfillment.application.usecase.WebhookService;
import com.abug.fulfillment.common.response.ApiResponse;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private final WebhookService webhookService;

    @PostMapping("/{providerId}")
    public ApiResponse<Void> receiveWebhook(
            @PathVariable String providerId,
            @RequestBody(required = false) String rawBody,
            @RequestHeader Map<String, String> headers) {
        webhookService.handleWebhook(providerId, rawBody == null ? "" : rawBody, headers);
        return ApiResponse.success(null);
    }
}

