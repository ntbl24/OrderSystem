package com.abug.payment;

import com.abug.payment.application.port.in.PaymentUseCase.CreatePaymentCommand;
import com.abug.payment.application.port.out.CurrentUserPort;
import com.abug.payment.application.port.out.PaymentProvider.*;
import com.abug.payment.application.port.out.PaymentRepository;
import com.abug.payment.application.usecase.PaymentProviderRegistry;
import com.abug.payment.application.usecase.PaymentService;
import com.abug.payment.application.usecase.PaymentWebhookService;
import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.domain.*;
import com.abug.payment.domain.model.Payment;
import com.abug.payment.domain.model.PaymentAttempt;
import com.abug.payment.domain.valueobject.OrderId;
import com.abug.payment.domain.valueobject.UserId;
import com.abug.payment.infrastructure.configuration.VNPayConfig;
import com.abug.payment.infrastructure.provider.VnPayPaymentProviderAdapter;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {
    @Mock private PaymentRepository payments;
    @Mock private CurrentUserPort currentUser;

    private final Instant now = Instant.parse("2026-12-06T09:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);

    private VnPayPaymentProviderAdapter vnPayAdapter;
    private PaymentService paymentService;
    private PaymentWebhookService webhookService;

    @BeforeEach
    void setUp() {
        VNPayConfig config = new VNPayConfig(
                "TESTTMN01",
                "0123456789abcdef0123456789abcdef",
                "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html",
                "https://sandbox.vnpayment.vn/merchant_webapi/api/transaction",
                "https://localhost:8888/api/v1/payment/vnpay/return",
                "127.0.0.1"
        );
        vnPayAdapter = new VnPayPaymentProviderAdapter(config, new OkHttpClient(), JsonMapper.builder().build());
        PaymentProviderRegistry registry = new PaymentProviderRegistry(List.of(vnPayAdapter));
        paymentService = new PaymentService(payments, registry, currentUser, clock);
        webhookService = new PaymentWebhookService(registry, payments, clock);
    }

    @Test
    void createPaymentAndInitiate_withVnPay_shouldGenerateSignedCheckoutUrlAndBeIdempotent() {
        OrderId orderId = OrderId.generate();
        UserId userId = UserId.generate();
        when(payments.findByAttemptIdempotencyKey("idem-1")).thenReturn(Optional.empty());
        when(payments.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(payments.save(any())).thenAnswer(i -> i.getArgument(0));

        Payment payment = paymentService.createPaymentAndInitiate(new CreatePaymentCommand(
                orderId, userId, 250_000L, "VND", "vnpay", "idem-1", "127.0.0.1", null));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(payment.getAttempts()).hasSize(1);
        PaymentAttempt attempt = payment.getAttempts().getFirst();
        assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.REQUIRES_ACTION);
        assertThat(attempt.getCheckoutUrl()).contains("vnp_Amount=25000000").contains("vnp_SecureHash=");

        when(payments.findByAttemptIdempotencyKey("idem-1")).thenReturn(Optional.of(payment));
        Payment replay = paymentService.createPaymentAndInitiate(new CreatePaymentCommand(
                orderId, userId, 250_000L, "VND", "vnpay", "idem-1", "127.0.0.1", null));
        assertThat(replay).isSameAs(payment);
    }

    @Test
    void webhook_whenValidSignedVnPayIpn_shouldCaptureAndRejectDuplicate() {
        OrderId orderId = OrderId.generate();
        Payment payment = Payment.create(orderId, UserId.generate(), 250_000L, "VND", now);
        PaymentAttempt attempt = payment.addAttempt("vnpay", "REF123", AttemptStatus.REQUIRES_ACTION, "idem-1", null, now.plusSeconds(900), now);

        // Build valid signed VNPay params by initiating and signing a callback map
        var init = vnPayAdapter.initiate(new PaymentInitiationCommand("REF123", 250_000L, "VND", "127.0.0.1", now, now.plusSeconds(900)));
        String query = init.checkoutUrl().substring(init.checkoutUrl().indexOf('?') + 1);
        Map<String, String> signedParams = new TreeMap<>();
        signedParams.put("vnp_TmnCode", "TESTTMN01");
        signedParams.put("vnp_TxnRef", "REF123");
        signedParams.put("vnp_Amount", "25000000");
        signedParams.put("vnp_CurrCode", "VND");
        signedParams.put("vnp_ResponseCode", "00");
        signedParams.put("vnp_TransactionStatus", "00");
        signedParams.put("vnp_TransactionNo", "14567890");
        // Extract vnp_SecureHash using a signed test request via tampered vs valid check:
        // Re-sign using VnPayPaymentProviderAdapter's initiate/verify contract? Let's sign with the same secret!
        String canonical = "vnp_Amount=25000000&vnp_CurrCode=VND&vnp_ResponseCode=00&vnp_TmnCode=TESTTMN01&vnp_TransactionNo=14567890&vnp_TransactionStatus=00&vnp_TxnRef=REF123";
        signedParams.put("vnp_SecureHash", hmacSha512("0123456789abcdef0123456789abcdef", canonical));

        when(payments.lockByAttemptProviderReference("REF123")).thenReturn(Optional.of(payment));
        when(payments.save(any())).thenAnswer(i -> i.getArgument(0));

        var ack1 = webhookService.handleWebhook("vnpay", new WebhookRequest(signedParams, null, Map.of()));
        assertThat(ack1.rspCode()).isEqualTo("00");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(payment.getCapturedAmount()).isEqualTo(250_000L);
        assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.CAPTURED);

        // Duplicate IPN
        var ack2 = webhookService.handleWebhook("vnpay", new WebhookRequest(signedParams, null, Map.of()));
        assertThat(ack2.rspCode()).isEqualTo("02");
        assertThat(payment.getTransactions()).hasSize(1);
    }

    @Test
    void webhook_whenTamperedSignature_shouldRejectWith97() {
        Map<String, String> tampered = Map.of(
                "vnp_TmnCode", "TESTTMN01",
                "vnp_TxnRef", "REF123",
                "vnp_Amount", "25000000",
                "vnp_CurrCode", "VND",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "14567890",
                "vnp_SecureHash", "deadbeef"
        );

        var ack = webhookService.handleWebhook("vnpay", new WebhookRequest(tampered, null, Map.of()));
        assertThat(ack.rspCode()).isEqualTo("97");
        verifyNoInteractions(payments);
    }

    @Test
    void refund_whenExceedsCapturedAmount_shouldThrowRefundExceedsCaptured() {
        Payment payment = Payment.create(OrderId.generate(), UserId.generate(), 200_000L, "VND", now);
        PaymentAttempt attempt = payment.addAttempt("vnpay", "REF123", AttemptStatus.REQUIRES_ACTION, "idem-1", null, now.plusSeconds(900), now);
        payment.recordCaptured(attempt.getId(), 200_000L, "14567890", "cap-1", now);
        when(payments.lockById(payment.getId())).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.refund(payment.getId(), 250_000L, "Over refund", "admin", "ref-1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.REFUND_EXCEEDS_CAPTURED));
    }

    @Test
    void vnPay_whenStandaloneAuthorizeOrCapture_shouldThrowUnsupportedCapability() {
        assertThatThrownBy(() -> vnPayAdapter.authorize(new AuthorizePaymentCommand("REF", 1000L, "VND", "k")))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PROVIDER_CAPABILITY_UNSUPPORTED));
        assertThatThrownBy(() -> vnPayAdapter.capture(new CapturePaymentCommand("REF", 1000L, "VND", "k")))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PROVIDER_CAPABILITY_UNSUPPORTED));
    }

    private static String hmacSha512(String secret, String data) {
        try {
            var mac = javax.crypto.Mac.getInstance("HmacSHA512");
            mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
