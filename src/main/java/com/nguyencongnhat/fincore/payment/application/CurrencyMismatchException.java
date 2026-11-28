package com.nguyencongnhat.fincore.payment.application;

public class CurrencyMismatchException extends RuntimeException {
    public CurrencyMismatchException() {
        super("wallet and transfer currencies must match");
    }
}
