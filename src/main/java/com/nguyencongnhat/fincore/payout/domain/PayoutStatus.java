package com.nguyencongnhat.fincore.payout.domain;

public enum PayoutStatus {
    CREATED,
    PROCESSING,
    RETRY_SCHEDULED,
    SUCCEEDED,
    FAILED
}
