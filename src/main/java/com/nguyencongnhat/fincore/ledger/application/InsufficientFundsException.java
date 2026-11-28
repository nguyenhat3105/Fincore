package com.nguyencongnhat.fincore.ledger.application;

public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException() {
        super("source wallet has insufficient funds");
    }
}
