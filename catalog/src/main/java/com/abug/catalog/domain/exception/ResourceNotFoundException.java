package com.abug.catalog.domain.exception;

public class ResourceNotFoundException extends CatalogDomainException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}

