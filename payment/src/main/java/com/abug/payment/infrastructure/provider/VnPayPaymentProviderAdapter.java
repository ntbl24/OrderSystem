package com.abug.payment.infrastructure.provider;

import com.abug.payment.application.port.out.PaymentProvider;
import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.domain.AttemptStatus;
import com.abug.payment.infrastructure.configuration.VNPayConfig;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Component
public class VnPayPaymentProviderAdapter implements PaymentProvider {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
    private static final long MAX_RESPONSE_SIZE = 32 * 1024;
    private static final MediaType JSON_TYPE = MediaType.get("application/json");

    private final VNPayConfig config;
    private final OkHttpClient http;
    private final JsonMapper json;

    public VnPayPaymentProviderAdapter(VNPayConfig config, OkHttpClient http, JsonMapper json) {
        this.config = config;
        this.http = http;
        this.json = json;
    }

    @Override
    public String providerCode() {
        return "vnpay";
    }

    @Override
    public PaymentInitiationResult initiate(PaymentInitiationCommand command) {
        if (!"VND".equalsIgnoreCase(command.currencyCode())) {
            throw new AppException(ErrorCode.INVALID_INPUT, "VNPay only supports VND");
        }
        long scaledAmount = Math.multiplyExact(command.amount(), 100L);
        Map<String, String> fields = new TreeMap<>();
        fields.put("vnp_Version", "2.1.0");
        fields.put("vnp_Command", "pay");
        fields.put("vnp_TmnCode", config.tmnCode());
        fields.put("vnp_Amount", Long.toString(scaledAmount));
        fields.put("vnp_CurrCode", "VND");
        fields.put("vnp_TxnRef", command.providerReference());
        fields.put("vnp_OrderInfo", "Payment " + command.providerReference());
        fields.put("vnp_OrderType", "other");
        fields.put("vnp_Locale", "vn");
        fields.put("vnp_ReturnUrl", config.returnUrl());
        fields.put("vnp_IpAddr", command.clientIp());
        fields.put("vnp_CreateDate", DATE.format(command.createdAt()));
        fields.put("vnp_ExpireDate", DATE.format(command.expiresAt()));
        String canonical = canonical(fields);
        String checkoutUrl = config.payUrl() + "?" + canonical + "&vnp_SecureHash=" + sign(canonical);
        return new PaymentInitiationResult(
                AttemptStatus.REQUIRES_ACTION,
                command.providerReference(),
                checkoutUrl,
                command.expiresAt()
        );
    }

    @Override
    public PaymentProviderResult authorize(AuthorizePaymentCommand command) {
        throw new AppException(ErrorCode.PROVIDER_CAPABILITY_UNSUPPORTED, "VNPay does not support standalone authorize");
    }

    @Override
    public PaymentProviderResult capture(CapturePaymentCommand command) {
        throw new AppException(ErrorCode.PROVIDER_CAPABILITY_UNSUPPORTED, "VNPay does not support standalone capture");
    }

    @Override
    public PaymentProviderResult cancel(CancelPaymentCommand command) {
        throw new AppException(ErrorCode.PROVIDER_CAPABILITY_UNSUPPORTED, "VNPay does not support void/cancel");
    }

    @Override
    public PaymentProviderResult refund(RefundPaymentCommand command) {
        if (!"VND".equalsIgnoreCase(command.currencyCode())) {
            throw new AppException(ErrorCode.INVALID_INPUT, "VNPay only supports VND");
        }
        long scaledAmount = Math.multiplyExact(command.amount(), 100L);
        String requestId = command.idempotencyKey().replaceAll("[^a-zA-Z0-9]", "");
        if (requestId.length() > 32) {
            requestId = requestId.substring(0, 32);
        }
        Instant now = Instant.now();
        Map<String, String> f = new LinkedHashMap<>();
        f.put("vnp_RequestId", requestId);
        f.put("vnp_Version", "2.1.0");
        f.put("vnp_Command", "refund");
        f.put("vnp_TmnCode", config.tmnCode());
        f.put("vnp_TransactionType", "02");
        f.put("vnp_TxnRef", command.providerReference());
        f.put("vnp_Amount", Long.toString(scaledAmount));
        f.put("vnp_OrderInfo", command.reason() == null ? "Refund " + command.providerReference() : command.reason());
        if (command.providerTransactionId() != null) {
            f.put("vnp_TransactionNo", command.providerTransactionId());
        }
        f.put("vnp_TransactionDate", DATE.format(command.transactionDate()));
        f.put("vnp_CreateBy", command.actor() == null ? "admin" : command.actor());
        f.put("vnp_CreateDate", DATE.format(now));
        f.put("vnp_IpAddr", config.serverIp());
        f.put("vnp_SecureHash", sign(join(f,
                "RequestId", "Version", "Command", "TmnCode", "TransactionType", "TxnRef",
                "Amount", "TransactionNo", "TransactionDate", "CreateBy", "CreateDate", "IpAddr", "OrderInfo")));

        Map<String, String> r = post(f);
        if (r.isEmpty() || !config.tmnCode().equals(r.get("vnp_TmnCode"))
                || !command.providerReference().equals(r.get("vnp_TxnRef"))) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.UNKNOWN, null, null, "Unverified refund response");
        }
        String code = r.get("vnp_ResponseCode");
        if ("00".equals(code)) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.SUCCEEDED, null, r.get("vnp_TransactionNo"), "Refunded");
        }
        if ("91".equals(code) || "94".equals(code) || "99".equals(code)) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.PENDING, null, null, "Pending refund: " + code);
        }
        return new PaymentProviderResult(PaymentProviderResult.Outcome.FAILED, null, null, "Refund failed: " + code);
    }

    @Override
    public PaymentProviderResult retrieve(String providerReference, Instant transactionDate) {
        String requestId = UUID.randomUUID().toString().replace("-", "");
        Instant now = Instant.now();
        Map<String, String> f = new LinkedHashMap<>();
        f.put("vnp_RequestId", requestId);
        f.put("vnp_Version", "2.1.0");
        f.put("vnp_Command", "querydr");
        f.put("vnp_TmnCode", config.tmnCode());
        f.put("vnp_TxnRef", providerReference);
        f.put("vnp_TransactionDate", DATE.format(transactionDate));
        f.put("vnp_CreateDate", DATE.format(now));
        f.put("vnp_IpAddr", config.serverIp());
        f.put("vnp_OrderInfo", "Query " + providerReference);
        f.put("vnp_SecureHash", sign(join(f,
                "RequestId", "Version", "Command", "TmnCode", "TxnRef",
                "TransactionDate", "CreateDate", "IpAddr", "OrderInfo")));

        Map<String, String> r = post(f);
        if (r.isEmpty() || !config.tmnCode().equals(r.get("vnp_TmnCode"))
                || !providerReference.equals(r.get("vnp_TxnRef"))) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.UNKNOWN, null, null, "Unverified querydr response");
        }
        // querydr uses a pipe-delimited response signature, not the redirect query-string signature.
        if (!equalSignature(r.get("vnp_SecureHash"), sign(join(r,
                "ResponseId", "Command", "ResponseCode", "Message", "TmnCode", "TxnRef", "Amount",
                "BankCode", "PayDate", "TransactionNo", "TransactionType", "TransactionStatus", "OrderInfo")))
                || !"00".equals(r.get("vnp_ResponseCode")) || !"querydr".equals(r.get("vnp_Command"))) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.UNKNOWN, null, null, "Unverified querydr response");
        }
        long verifiedAmount;
        try {
            long scaled = Long.parseLong(r.getOrDefault("vnp_Amount", ""));
            if (scaled <= 0 || scaled % 100 != 0) throw new NumberFormatException();
            verifiedAmount = scaled / 100;
        } catch (NumberFormatException invalid) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.UNKNOWN, null, null, "Invalid querydr amount");
        }
        String status = r.get("vnp_TransactionStatus");
        String type = r.get("vnp_TransactionType");
        if ("02".equals(type) && "00".equals(status)) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.REFUNDED, null, r.get("vnp_TransactionNo"), "Refunded");
        }
        if ("01".equals(type) && "00".equals(status) && r.getOrDefault("vnp_TransactionNo", "").matches("[1-9][0-9]{0,31}")) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.SUCCEEDED, r.get("vnp_TransactionNo"), null, "Succeeded", verifiedAmount, "VND");
        }
        if ("01".equals(status)) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.PENDING, null, null, "Pending");
        }
        if ("01".equals(type) && Set.of("02", "04", "05", "06", "07", "09").contains(status)) {
            return new PaymentProviderResult(PaymentProviderResult.Outcome.FAILED, null, null, "Failed: " + status, verifiedAmount, "VND");
        }
        return new PaymentProviderResult(PaymentProviderResult.Outcome.UNKNOWN, null, null, "Unknown querydr status");
    }

    @Override
    public boolean verifyWebhook(WebhookRequest request) {
        Map<String, String> params = request.params() == null ? Map.of() : request.params();
        return equalSignature(params.get("vnp_SecureHash"), sign(canonical(params)));
    }

    @Override
    public NormalizedWebhookEvent parseWebhook(WebhookRequest request) {
        Map<String, String> fields = request.params() == null ? Map.of() : request.params();
        if (!verifyWebhook(request)) {
            return new NormalizedWebhookEvent(false, false, fields.get("vnp_TxnRef"), null, 0L, null, false, null);
        }
        String respCode = fields.getOrDefault("vnp_ResponseCode", "");
        String txStatus = fields.getOrDefault("vnp_TransactionStatus", "");
        boolean succeeded = "00".equals(respCode) && "00".equals(txStatus);

        long amount = 0L;
        boolean validAmount = false;
        String rawAmount = fields.getOrDefault("vnp_Amount", "");
        try {
            long units = Long.parseLong(rawAmount);
            if (units > 0 && units % 100L == 0 && Long.toString(units).equals(rawAmount)) {
                amount = units / 100L;
                validAmount = true;
            }
        } catch (NumberFormatException ignored) {
            validAmount = false;
        }

        boolean payloadValid = config.tmnCode().equals(fields.get("vnp_TmnCode"))
                && validAmount
                && respCode.matches("[0-9]{2}")
                && Set.of("00", "01", "02", "04", "05", "06", "07", "09").contains(txStatus)
                && (!succeeded || fields.getOrDefault("vnp_TransactionNo", "").matches("[1-9][0-9]{0,31}"));

        return new NormalizedWebhookEvent(
                true,
                payloadValid,
                fields.get("vnp_TxnRef"),
                fields.get("vnp_TransactionNo"),
                amount,
                fields.get("vnp_CurrCode"),
                succeeded,
                txStatus
        );
    }

    private Map<String, String> post(Map<String, String> payload) {
        try {
            RequestBody body = RequestBody.create(json.writeValueAsString(payload), JSON_TYPE);
            Request req = new Request.Builder().url(config.apiUrl()).post(body).build();
            try (Response res = http.newCall(req).execute()) {
                if (!res.isSuccessful() || res.body() == null) {
                    return Map.of();
                }
                byte[] bytes = res.body().byteStream().readNBytes((int) MAX_RESPONSE_SIZE + 1);
                if (bytes.length > MAX_RESPONSE_SIZE) {
                    return Map.of();
                }
                @SuppressWarnings("unchecked")
                Map<String, String> parsed = json.readValue(bytes, Map.class);
                return parsed == null ? Map.of() : parsed;
            }
        } catch (IOException ex) {
            return Map.of();
        }
    }

    private static String canonical(Map<String, String> params) {
        Map<String, String> sorted = new TreeMap<>(params);
        sorted.remove("vnp_SecureHash");
        sorted.remove("vnp_SecureHashType");
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : sorted.entrySet()) {
            if (e.getValue() == null || e.getValue().isBlank()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append('&');
            }
            sb.append(URLEncoder.encode(e.getKey(), StandardCharsets.US_ASCII));
            sb.append('=');
            sb.append(URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII));
        }
        return sb.toString();
    }

    private static String join(Map<String, String> fields, String... keys) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) {
                sb.append('|');
            }
            String v = fields.get("vnp_" + keys[i]);
            if (v != null) {
                sb.append(v);
            }
        }
        return sb.toString();
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(config.secretKey().getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign VNPay payload", ex);
        }
    }

    private static boolean equalSignature(String actual, String expected) {
        if (actual == null || expected == null) {
            return false;
        }
        return MessageDigest.isEqual(
                actual.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII),
                expected.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII)
        );
    }
}

