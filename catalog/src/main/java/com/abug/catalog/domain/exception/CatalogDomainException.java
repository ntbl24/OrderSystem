package com.abug.catalog.domain.exception;

public abstract class CatalogDomainException extends RuntimeException {
    protected CatalogDomainException(String message) {
        super(message);
    }
}

