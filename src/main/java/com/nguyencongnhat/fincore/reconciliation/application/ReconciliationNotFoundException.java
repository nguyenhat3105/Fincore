package com.nguyencongnhat.fincore.reconciliation.application;

public class ReconciliationNotFoundException extends RuntimeException {
    public ReconciliationNotFoundException() {
        super("reconciliation resource was not found");
    }
}
