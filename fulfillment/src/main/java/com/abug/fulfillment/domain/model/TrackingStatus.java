package com.abug.fulfillment.domain.model;

public enum TrackingStatus {
    LABEL_CREATED,
    PICKED_UP,
    IN_TRANSIT,
    OUT_FOR_DELIVERY,
    DELIVERY_ATTEMPT_FAILED,
    DELIVERED,
    RETURNING_TO_SENDER,
    RETURNED_TO_SENDER
}

