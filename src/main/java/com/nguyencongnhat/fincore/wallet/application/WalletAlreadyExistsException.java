package com.nguyencongnhat.fincore.wallet.application;

public class WalletAlreadyExistsException extends RuntimeException {
    public WalletAlreadyExistsException() {
        super("wallet already exists for this currency");
    }
}
