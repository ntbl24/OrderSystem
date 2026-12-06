package com.abug.catalog.common.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    UNCATEGORIZED_EXCEPTION(-9999, "Uncategorized error", HttpStatus.INTERNAL_SERVER_ERROR),
    INTERNAL_SERVER_ERROR(-9999, "Internal server error", HttpStatus.INTERNAL_SERVER_ERROR),
    BAD_REQUEST(-9999, "Bad request", HttpStatus.BAD_REQUEST),

    INVALID_KEY(-1001, "Invalid message key", HttpStatus.BAD_REQUEST),
    INVALID_INPUT(-1002, "Invalid input data", HttpStatus.BAD_REQUEST),
    BUSINESS_RULE_VIOLATION(-1003, "Business rule violation", HttpStatus.BAD_REQUEST),

    UNAUTHENTICATED(-1006, "Authentication required", HttpStatus.UNAUTHORIZED),
    UNAUTHORIZED(-1007, "Access denied", HttpStatus.FORBIDDEN),

    RESOURCE_NOT_FOUND(-1008, "Resource not found", HttpStatus.NOT_FOUND),
    CATALOG_NOT_FOUND(-1008, "Catalog not found", HttpStatus.NOT_FOUND),

    CONFLICT(-1009, "Conflicting operation", HttpStatus.CONFLICT),
    CATALOG_EXISTED(-1010, "Catalog already existed", HttpStatus.CONFLICT);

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
