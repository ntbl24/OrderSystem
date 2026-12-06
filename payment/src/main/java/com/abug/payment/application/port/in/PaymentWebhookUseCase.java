package com.abug.payment.application.port.in;

import com.abug.payment.application.port.out.PaymentProvider.WebhookRequest;

public interface PaymentWebhookUseCase {
    WebhookAck handleWebhook(String provider, WebhookRequest request);

    ReturnView returnView(String provider, WebhookRequest request);

    record WebhookAck(String rspCode, String message) {}

    record ReturnView(boolean signatureValid, boolean succeeded, String providerReference, String message) {}
}

