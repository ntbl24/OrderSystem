package com.abug.fulfillment.common.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    UNCATEGORIZED_EXCEPTION(-9999, "Uncategorized error", HttpStatus.INTERNAL_SERVER_ERROR),
    INTERNAL_SERVER_ERROR(-9999, "Internal server error", HttpStatus.INTERNAL_SERVER_ERROR),
    BAD_REQUEST(-9999, "Bad request", HttpStatus.BAD_REQUEST),

    INVALID_KEY(-1001, "Invalid message key", HttpStatus.BAD_REQUEST),
    INVALID_INPUT(-1002, "Invalid input data", HttpStatus.BAD_REQUEST),

    UNAUTHENTICATED(-1006, "Authentication required", HttpStatus.UNAUTHORIZED),
    WEBHOOK_SIGNATURE_INVALID(-1006, "Invalid webhook signature", HttpStatus.UNAUTHORIZED),

    UNAUTHORIZED(-1007, "Access denied", HttpStatus.FORBIDDEN),

    RESOURCE_NOT_FOUND(-1008, "Resource not found", HttpStatus.NOT_FOUND),
    ORDER_NOT_FOUND(-1008, "Order not found", HttpStatus.NOT_FOUND),
    FULFILLMENT_NOT_FOUND(-1008, "Fulfillment not found", HttpStatus.NOT_FOUND),
    FULFILLMENT_ORDER_NOT_FOUND(-1008, "Fulfillment order not found", HttpStatus.NOT_FOUND),
    SHIPPING_OPTION_NOT_FOUND(-1008, "Shipping option not found", HttpStatus.NOT_FOUND),
    SHIPPING_RATE_NOT_FOUND(-1008, "Shipping rate not found", HttpStatus.NOT_FOUND),
    HOLD_NOT_FOUND(-1008, "Fulfillment hold not found", HttpStatus.NOT_FOUND),
    PROVIDER_NOT_FOUND(-1008, "Fulfillment provider not found", HttpStatus.NOT_FOUND),

    CONFLICT(-1009, "Conflicting operation", HttpStatus.CONFLICT),
    SHIPPING_OPTION_EXISTED(-1010, "Shipping option code already exists", HttpStatus.CONFLICT),
    IDEMPOTENCY_CONFLICT(-1011, "Conflicting or concurrent operation; retry with the same idempotency key", HttpStatus.CONFLICT),
    SHIPPING_OPTION_UNAVAILABLE(-1012, "Shipping option is no longer available", HttpStatus.CONFLICT),
    FULFILLMENT_ORDER_ON_HOLD(-1013, "Fulfillment order is currently on hold", HttpStatus.CONFLICT),
    FULFILLMENT_ORDER_NOT_FULFILLABLE(-1014, "Fulfillment order cannot be fulfilled in its current state", HttpStatus.CONFLICT),
    FULFILLMENT_ALREADY_SHIPPED(-1015, "Fulfillment has already been shipped and cannot be canceled", HttpStatus.CONFLICT),
    FULFILLMENT_ALREADY_CANCELED(-1016, "Fulfillment is already canceled", HttpStatus.CONFLICT),
    INVALID_STATE_TRANSITION(-1017, "Invalid state transition", HttpStatus.CONFLICT),

    NO_SHIPPING_OPTION(-1020, "No suitable shipping option available", HttpStatus.UNPROCESSABLE_ENTITY),
    ADDRESS_NOT_SERVICEABLE(-1021, "Destination address is not serviceable", HttpStatus.UNPROCESSABLE_ENTITY),
    QUANTITY_EXCEEDS_REMAINING(-1022, "Requested quantity exceeds remaining quantity", HttpStatus.UNPROCESSABLE_ENTITY),

    INVENTORY_CONSUME_FAILED(-1030, "Inventory failed to confirm reservation consumption", HttpStatus.BAD_GATEWAY),
    PROVIDER_ERROR(-1031, "Fulfillment provider error", HttpStatus.BAD_GATEWAY);

    private final int code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public int getStatus() {
        return httpStatus.value();
    }
}
