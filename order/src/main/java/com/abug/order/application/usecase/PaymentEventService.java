package com.abug.order.application.usecase;

import com.abug.order.application.port.in.PaymentEventUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PaymentEventService implements PaymentEventUseCase {
    private final PaymentCaptureService captures;
    private final PaymentRefundService refunds;

    @Override
    public void paymentSucceeded(PaymentEvent event) {
        captures.capture(event);
    }

    @Override
    public void paymentRefunded(PaymentEvent event) {
        refunds.recordRefund(event);
    }
}
