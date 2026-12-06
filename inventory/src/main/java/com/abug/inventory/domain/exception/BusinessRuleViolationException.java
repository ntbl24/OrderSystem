package com.abug.inventory.domain.exception;

public class BusinessRuleViolationException extends InventoryDomainException {
    public BusinessRuleViolationException(String message) {
        super(message);
    }
}

