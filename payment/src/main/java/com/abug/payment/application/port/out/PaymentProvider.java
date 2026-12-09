package com.abug.payment.application.port.out;

import com.abug.payment.domain.AttemptStatus;

import java.time.Instant;
import java.util.Map;

public interface PaymentProvider {
    String providerCode();

    PaymentInitiationResult initiate(PaymentInitiationCommand command);

    PaymentProviderResult authorize(AuthorizePaymentCommand command);

    PaymentProviderResult capture(CapturePaymentCommand command);

    PaymentProviderResult refund(RefundPaymentCommand command);

    PaymentProviderResult cancel(CancelPaymentCommand command);

    PaymentProviderResult retrieve(String providerReference, Instant transactionDate);

    boolean verifyWebhook(WebhookRequest request);

    NormalizedWebhookEvent parseWebhook(WebhookRequest request);

    record PaymentInitiationCommand(
            String providerReference,
            long amount,
            String currencyCode,
            String clientIp,
            Instant createdAt,
            Instant expiresAt
    ) {}

    record PaymentInitiationResult(
            AttemptStatus attemptStatus,
            String providerReference,
            String checkoutUrl,
            Instant expiresAt
    ) {}

    record AuthorizePaymentCommand(String providerReference, long amount, String currencyCode, String idempotencyKey) {}

    record CapturePaymentCommand(String providerReference, long amount, String currencyCode, String idempotencyKey) {}

    record RefundPaymentCommand(
            String providerReference,
            String providerTransactionId,
            long amount,
            String currencyCode,
            String reason,
            String actor,
            Instant transactionDate,
            String idempotencyKey
    ) {}

    record CancelPaymentCommand(String providerReference, String idempotencyKey) {}

    record PaymentProviderResult(
            Outcome outcome,
            String providerTransactionId,
            String providerRefundId,
            String message,
            Long verifiedAmount,
            String verifiedCurrency
    ) {
        public PaymentProviderResult(Outcome outcome, String providerTransactionId, String providerRefundId, String message) {
            this(outcome, providerTransactionId, providerRefundId, message, null, null);
        }
        public enum Outcome {
            SUCCEEDED,
            PENDING,
            FAILED,
            UNKNOWN,
            REFUNDED
        }
    }

    record WebhookRequest(Map<String, String> params, String rawBody, Map<String, String> headers) {}

    record NormalizedWebhookEvent(
            boolean signatureValid,
            boolean payloadValid,
            String providerReference,
            String providerTransactionId,
            long amount,
            String currencyCode,
            boolean succeeded,
            String rawStatusCode
    ) {}
}

