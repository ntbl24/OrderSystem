package com.abug.payment;

import com.abug.payment.application.port.in.PaymentUseCase;
import com.abug.payment.application.port.in.PaymentWebhookUseCase;
import com.abug.payment.application.port.in.PaymentWebhookUseCase.WebhookAck;
import com.abug.payment.domain.valueobject.OrderId;
import com.abug.payment.domain.model.Payment;
import com.abug.payment.domain.valueobject.UserId;
import com.abug.payment.infrastructure.configuration.CustomJwtDecoder;
import com.abug.payment.infrastructure.configuration.SecurityConfig;
import com.abug.payment.infrastructure.web.controller.AdminPaymentController;
import com.abug.payment.infrastructure.web.controller.InternalPaymentController;
import com.abug.payment.infrastructure.web.controller.PaymentController;
import com.abug.payment.infrastructure.web.controller.VnPayCallbackController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        PaymentController.class,
        InternalPaymentController.class,
        AdminPaymentController.class,
        VnPayCallbackController.class
})
@Import(SecurityConfig.class)
class PaymentControllerTest {
    @Autowired
    private MockMvc mvc;

    @MockitoBean private PaymentUseCase paymentUseCase;
    @MockitoBean private PaymentWebhookUseCase webhookUseCase;
    @MockitoBean private CustomJwtDecoder customJwtDecoder;

    private Payment payment;
    private UUID buyerId;

    @BeforeEach
    void setUp() {
        buyerId = UUID.randomUUID();
        payment = Payment.create(OrderId.generate(), UserId.of(buyerId), 300_000L, "VND", Instant.parse("2026-12-06T09:00:00Z"));
    }

    @Test
    void buyerGetPayment_whenAuthenticated_shouldReturn200() throws Exception {
        when(paymentUseCase.getForBuyer(payment.getId())).thenReturn(payment);

        mvc.perform(get("/payments/{id}", payment.getId().value())
                        .with(jwt().jwt(j -> j.subject(buyerId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(300_000))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void internalCreatePayment_whenMissingAuthority_shouldReturn403() throws Exception {
        mvc.perform(post("/internal/payments")
                        .with(jwt().jwt(j -> j.subject(buyerId.toString())))
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + payment.getOrderId().value() + "\",\"amount\":300000,\"currencyCode\":\"VND\",\"provider\":\"vnpay\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(paymentUseCase);
    }

    @Test
    void internalCreatePayment_whenAuthorized_shouldReturn201() throws Exception {
        when(paymentUseCase.createPaymentAndInitiate(any())).thenReturn(payment);

        mvc.perform(post("/internal/payments")
                        .with(jwt().authorities(new SimpleGrantedAuthority("payment:internal")))
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + payment.getOrderId().value() + "\",\"amount\":300000,\"currencyCode\":\"VND\",\"provider\":\"vnpay\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(payment.getId().value().toString()));
    }

    @Test
    void adminRefund_whenNotAdmin_shouldReturn403() throws Exception {
        mvc.perform(post("/admin/payments/{id}/refund", payment.getId().value())
                        .with(jwt().jwt(j -> j.subject(buyerId.toString())))
                        .header("Idempotency-Key", "ref-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100000,\"reason\":\"Damaged\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(paymentUseCase);
    }

    @Test
    void webhook_whenPublicRequest_shouldBePermittedWithoutJwt() throws Exception {
        when(webhookUseCase.handleWebhook(any(), any())).thenReturn(new WebhookAck("00", "Confirm Success"));

        mvc.perform(get("/vnpay/ipn").param("vnp_TxnRef", "REF123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rspCode").value("00"));
    }
}
