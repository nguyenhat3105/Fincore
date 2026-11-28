package com.nguyencongnhat.fincore.ledger.domain;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Objects;

public record JournalEntry(
        JournalEntryId id,
        String referenceType,
        String referenceId,
        String idempotencyKey,
        String description,
        Currency currency,
        List<Posting> postings,
        Instant postedAt,
        Instant createdAt) {
    public JournalEntry {
        Objects.requireNonNull(id);
        if (referenceType == null || referenceType.isBlank())
            throw new IllegalArgumentException("reference type must not be blank");
        if (referenceId == null || referenceId.isBlank())
            throw new IllegalArgumentException("reference id must not be blank");
        if (idempotencyKey == null || idempotencyKey.isBlank())
            throw new IllegalArgumentException("idempotency key must not be blank");
        if (description == null || description.isBlank())
            throw new IllegalArgumentException("description must not be blank");
        Objects.requireNonNull(currency);
        postings = List.copyOf(postings);
        if (postings.size() < 2) throw new UnbalancedJournalException();
        long debit = 0;
        long credit = 0;
        for (Posting posting : postings) {
            if (!currency.equals(posting.currency())) {
                throw new IllegalArgumentException(
                        "posting currencies must match journal currency");
            }
            if (posting.direction() == PostingDirection.DEBIT)
                debit = Math.addExact(debit, posting.amountMinor());
            else credit = Math.addExact(credit, posting.amountMinor());
        }
        if (debit != credit) throw new UnbalancedJournalException();
        Objects.requireNonNull(postedAt);
        Objects.requireNonNull(createdAt);
    }
}
