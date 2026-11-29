package com.nguyencongnhat.fincore.settlement.application;

public class SettlementBatchNotFoundException extends RuntimeException {
    public SettlementBatchNotFoundException() {
        super("settlement batch was not found");
    }
}
