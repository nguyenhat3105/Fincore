package com.nguyencongnhat.fincore.identity.application;

public class AccountLockedException extends RuntimeException {
    public AccountLockedException() {
        super("account is not active");
    }
}
