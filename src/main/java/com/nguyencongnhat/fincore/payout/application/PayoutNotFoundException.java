package com.nguyencongnhat.fincore.payout.application;

public class PayoutNotFoundException extends RuntimeException {
    public PayoutNotFoundException() {
        super("payout was not found");
    }
}
