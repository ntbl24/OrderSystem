package com.abug.payment.domain.model;

import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import com.abug.payment.domain.AttemptStatus;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public final class PaymentAttempt {
    private final UUID id;
    private final String provider;
    private String providerReference;
    private AttemptStatus status;
    private final String idempotencyKey;
    private String checkoutUrl;
    private Instant expiresAt;
    private final Instant createdAt;
    private Instant updatedAt;

    public PaymentAttempt(
            UUID id,
            String provider,
            String providerReference,
            AttemptStatus status,
            String idempotencyKey,
            String checkoutUrl,
            Instant expiresAt,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "Attempt id cannot be null");
        if (provider == null || provider.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Provider is required");
        }
        this.provider = provider.trim().toLowerCase(Locale.ROOT);
        this.providerReference = providerReference;
        this.status = Objects.requireNonNull(status, "Attempt status is required");
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Idempotency key is required");
        }
        this.idempotencyKey = idempotencyKey.trim();
        this.checkoutUrl = checkoutUrl;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
        this.updatedAt = updatedAt == null ? this.createdAt : updatedAt;
    }

    public static PaymentAttempt create(
            String provider,
            String providerReference,
            AttemptStatus status,
            String idempotencyKey,
            String checkoutUrl,
            Instant expiresAt,
            Instant now
    ) {
        return new PaymentAttempt(
                UUID.randomUUID(),
                provider,
                providerReference,
                status,
                idempotencyKey,
                checkoutUrl,
                expiresAt,
                now,
                now
        );
    }

    public void updateInitiation(String providerReference, AttemptStatus status, String checkoutUrl, Instant expiresAt, Instant now) {
        if (providerReference != null && !providerReference.isBlank()) {
            this.providerReference = providerReference;
        }
        if (status != null) {
            this.status = status;
        }
        if (checkoutUrl != null) {
            this.checkoutUrl = checkoutUrl;
        }
        if (expiresAt != null) {
            this.expiresAt = expiresAt;
        }
        this.updatedAt = now;
    }

    public void transitionTo(AttemptStatus target, Instant now) {
        this.status = Objects.requireNonNull(target);
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getProvider() { return provider; }
    public String getProviderReference() { return providerReference; }
    public AttemptStatus getStatus() { return status; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getCheckoutUrl() { return checkoutUrl; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}

