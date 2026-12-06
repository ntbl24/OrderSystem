package com.abug.inventory.domain.exception;

public class InsufficientStockException extends InventoryDomainException {
    public InsufficientStockException(String message) {
        super(message);
    }
}

