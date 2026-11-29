package com.nguyencongnhat.fincore.settlement.application;

public class NoPendingSettlementItemsException extends RuntimeException {
    public NoPendingSettlementItemsException() {
        super("no pending settlement items are available");
    }
}
