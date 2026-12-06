package com.abug.payment.domain;

public enum PaymentStatus {
    PENDING,
    AUTHORIZED,
    PARTIALLY_PAID,
    PAID,
    FAILED,
    CANCELED,
    PARTIALLY_REFUNDED,
    REFUNDED
}

