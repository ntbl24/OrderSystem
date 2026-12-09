package com.abug.payment.application.usecase;

import com.abug.payment.application.port.in.PaymentWebhookUseCase;
import com.abug.payment.application.port.out.CheckoutPaymentPort;
import com.abug.payment.application.port.out.PaymentProvider;
import com.abug.payment.application.port.out.PaymentProvider.NormalizedWebhookEvent;
import com.abug.payment.application.port.out.PaymentProvider.WebhookRequest;
import com.abug.payment.application.port.out.PaymentRepository;
import com.abug.payment.domain.model.Payment;
import com.abug.payment.domain.model.PaymentAttempt;
import com.abug.payment.domain.PaymentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class PaymentWebhookService implements PaymentWebhookUseCase {
    private final PaymentProviderRegistry providerRegistry;
    private final PaymentRepository payments;
    private final Clock clock;

    // Optional setter preserves the public three-argument constructor used by existing clients/tests.
    private CheckoutPaymentPort checkout;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setCheckout(CheckoutPaymentPort checkout) {
        this.checkout = checkout;
    }

    @Override
    @Transactional
    public WebhookAck handleWebhook(String providerCode, WebhookRequest request) {
        PaymentProvider provider = providerRegistry.resolve(providerCode);
        NormalizedWebhookEvent event = provider.parseWebhook(request);
        if (!event.signatureValid()) {
            return new WebhookAck("97", "Invalid Signature");
        }
        if (!event.payloadValid() || event.providerReference() == null || event.providerReference().isBlank()) {
            return new WebhookAck("99", "Invalid Input");
        }

        Payment payment = payments.lockByAttemptProviderReference(event.providerReference()).orElse(null);
        if (payment == null) {
            return new WebhookAck("01", "Order not Found");
        }

        if (payment.getAmount() != event.amount() || !payment.getCurrencyCode().equalsIgnoreCase(event.currencyCode())) {
            return new WebhookAck("04", "Invalid Amount");
        }

        PaymentAttempt attempt = payment.findAttemptByProviderReference(event.providerReference()).orElse(null);
        if (attempt == null) {
            return new WebhookAck("01", "Attempt not Found");
        }

        if (!event.succeeded() && "01".equals(event.rawStatusCode())) {
            return new WebhookAck("00", "Pending; no verified failure");
        }
        if (event.succeeded()) {
            String idemKey = "webhook:" + provider.providerCode() + ":" + event.providerTransactionId();
            boolean captured = payment.recordVerifiedCapture(attempt.getId(), event.amount(), event.providerTransactionId(), idemKey, clock.instant());
            if (!captured) return new WebhookAck("02", "Order already confirmed");
        } else {
            payment.recordFailed(attempt.getId(), clock.instant());
        }
        payments.save(payment);
        if (checkout != null) {
            checkout.captures(payment);
            if (!event.succeeded()) checkout.failed(payment, attempt.getId(), "PROVIDER_" + event.rawStatusCode());
        }
        return new WebhookAck("00", "Confirm Success");
    }

    @Override
    @Transactional(readOnly = true)
    public ReturnView returnView(String providerCode, WebhookRequest request) {
        PaymentProvider provider = providerRegistry.resolve(providerCode);
        NormalizedWebhookEvent event = provider.parseWebhook(request);
        if (!event.signatureValid()) {
            return new ReturnView(false, false, event.providerReference(), "Invalid signature");
        }
        return new ReturnView(
                true,
                event.payloadValid() && event.succeeded(),
                event.providerReference(),
                event.succeeded() ? "Payment submitted" : "Payment failed or canceled"
        );
    }
}

