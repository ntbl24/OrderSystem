package com.abug.payment.domain;

public enum AttemptStatus {
    CREATED,
    REQUIRES_ACTION,
    PENDING,
    AUTHORIZED,
    CAPTURED,
    FAILED,
    CANCELED
}

