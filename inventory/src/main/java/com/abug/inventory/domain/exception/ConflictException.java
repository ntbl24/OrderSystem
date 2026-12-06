package com.abug.inventory.domain.exception;

public class ConflictException extends InventoryDomainException {
    public ConflictException(String message) {
        super(message);
    }
}

