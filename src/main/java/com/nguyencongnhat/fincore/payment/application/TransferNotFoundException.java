package com.nguyencongnhat.fincore.payment.application;

public class TransferNotFoundException extends RuntimeException {
    public TransferNotFoundException() {
        super("transfer was not found");
    }
}
