package com.abug.payment;

import com.abug.payment.application.port.out.PaymentProvider.PaymentProviderResult.Outcome;
import com.abug.payment.infrastructure.configuration.VNPayConfig;
import com.abug.payment.infrastructure.provider.VnPayPaymentProviderAdapter;
import okhttp3.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class VnPayQueryVerificationTest {
    final String secret = "0123456789abcdef0123456789abcdef";
    final JsonMapper json = JsonMapper.builder().build();
    Map<String, String> success() {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("vnp_ResponseId", "response-1"); r.put("vnp_Command", "querydr");
        r.put("vnp_ResponseCode", "00"); r.put("vnp_Message", "Success");
        r.put("vnp_TmnCode", "TESTTMN01"); r.put("vnp_TxnRef", "reference-1");
        r.put("vnp_Amount", "25000000"); r.put("vnp_BankCode", "NCB");
        r.put("vnp_PayDate", "20261208160000"); r.put("vnp_TransactionNo", "987654321");
        r.put("vnp_TransactionType", "01"); r.put("vnp_TransactionStatus", "00");
        r.put("vnp_OrderInfo", "Payment reference-1"); return r;
    }
    void sign(Map<String, String> response) throws Exception {
        String canonical = String.join("|", response.values());
        Mac mac = Mac.getInstance("HmacSHA512"); mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        response.put("vnp_SecureHash", HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8))));
    }
    VnPayPaymentProviderAdapter provider(Map<String, String> result) throws Exception {
        OkHttpClient client = mock(OkHttpClient.class); Call call = mock(Call.class);
        when(client.newCall(any())).thenReturn(call);
        when(call.execute()).thenReturn(new Response.Builder().request(new Request.Builder().url("https://sandbox.example/query").build())
                .protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(ResponseBody.create(json.writeValueAsString(result), MediaType.get("application/json"))).build());
        return new VnPayPaymentProviderAdapter(new VNPayConfig("TESTTMN01", secret, "https://sandbox.example/pay", "https://sandbox.example/query", "https://return.example", "127.0.0.1"), client, json);
    }
    @Test void validSignedQueryReturnsVerifiedAmountCurrencyAndSourceIdentity() throws Exception {
        var r = success(); sign(r);
        var result = provider(r).retrieve("reference-1", Instant.parse("2026-12-08T09:00:00Z"));
        assertThat(result.outcome()).isEqualTo(Outcome.SUCCEEDED);
        assertThat(result.verifiedAmount()).isEqualTo(250000);
        assertThat(result.verifiedCurrency()).isEqualTo("VND");
        assertThat(result.providerTransactionId()).isEqualTo("987654321");
    }
    @Test void tamperedQueryCannotCaptureMoney() throws Exception {
        var r = success(); sign(r); r.put("vnp_Amount", "10000");
        assertThat(provider(r).retrieve("reference-1", Instant.now()).outcome()).isEqualTo(Outcome.UNKNOWN);
    }
    @Test void signedMissingStatusIsUnknownNotVerifiedFailure() throws Exception {
        var r = success(); r.put("vnp_TransactionStatus", ""); sign(r);
        assertThat(provider(r).retrieve("reference-1", Instant.now()).outcome()).isEqualTo(Outcome.UNKNOWN);
    }
}
