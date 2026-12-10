package com.abug.order.infrastructure.external.httpclient;

import com.abug.order.application.port.out.CheckoutCartPort;
import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;
import com.abug.order.domain.valueobject.CartId;
import com.abug.order.domain.valueobject.UserId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Component
public class CheckoutCartAdapter implements CheckoutCartPort {
    private final RestClient client;
    private final String token;
    private final ObjectMapper json;

    public CheckoutCartAdapter(
            @Value("${app.services.cart.url:http://localhost:8082/cart}") String url,
            @Value("${app.checkout.cart-service-token:}") String token,
            ObjectMapper json
    ) {
        var http = java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
        this.token = token;
        this.json = json;
    }

    @Override
    public LockedCart lock(UUID checkoutId, UserId buyerId, CartId cartId, long version, long total, String currency) {
        if (token.isBlank()) {
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Checkout service credentials are not configured");
        }
        try {
            String body = client.post()
                    .uri("/internal/carts/{id}/checkout-lock", cartId.value())
                    .headers(h -> h.setBearerAuth(token))
                    .body(Map.of(
                            "checkoutId", checkoutId,
                            "buyerId", buyerId.value(),
                            "expectedVersion", version,
                            "expectedTotal", total,
                            "currencyCode", currency
                    ))
                    .retrieve()
                    .body(String.class);
            var envelope = json.readTree(body);
            if (envelope.path("code").asInt() != 1000 || !envelope.hasNonNull("data")) {
                throw new IllegalStateException("Invalid Cart response");
            }
            return json.treeToValue(envelope.get("data"), LockedCart.class);
        } catch (HttpClientErrorException ex) {
            int status = ex.getStatusCode().value();
            if (status == 400 || status == 403 || status == 404 || status == 409) {
                return new LockedCart(false, "CART_REJECTED", null);
            }
            throw new IllegalStateException("Cart service error: " + status, ex);
        }
    }
}
