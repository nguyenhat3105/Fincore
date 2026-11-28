package com.nguyencongnhat.fincore.wallet.application;

public class WalletNotFoundException extends RuntimeException {
    public WalletNotFoundException() {
        super("wallet was not found");
    }
}
