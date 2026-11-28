package com.nguyencongnhat.fincore.ledger.domain;

public class UnbalancedJournalException extends IllegalArgumentException {
    public UnbalancedJournalException() {
        super("journal entry debit and credit totals must match");
    }
}
