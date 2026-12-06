package com.abug.inventory.application.port.out;

public interface IdempotencyPort {
    /**
     * Checks whether the operation + referenceId was already processed.
     * If already processed with the same payloadHash, returns true (caller should replay/return).
     * If already processed with a different payloadHash, throws ConflictException.
     * If not processed yet, records the key and returns false (caller proceeds with mutation).
     */
    boolean checkAndRecord(String operation, String referenceId, String payloadHash);
}

