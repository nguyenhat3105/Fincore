package com.nguyencongnhat.fincore.ledger.application;

public class IdempotencyConflictException extends RuntimeException {
    public IdempotencyConflictException() {
        super("idempotency key was already used for a different request");
    }
}
