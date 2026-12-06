package com.abug.inventory.domain.exception;

public class ResourceNotFoundException extends InventoryDomainException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}

