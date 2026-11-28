package com.nguyencongnhat.fincore.ledger.application;

import com.nguyencongnhat.fincore.audit.application.port.in.RecordAuditUseCase;
import com.nguyencongnhat.fincore.ledger.application.port.in.GetAccountBalanceUseCase;
import com.nguyencongnhat.fincore.ledger.application.port.in.PostTestDepositUseCase;
import com.nguyencongnhat.fincore.ledger.application.port.in.PostTransferUseCase;
import com.nguyencongnhat.fincore.ledger.application.port.in.ProvisionLedgerAccountUseCase;
import com.nguyencongnhat.fincore.ledger.application.port.out.LedgerRepository;
import com.nguyencongnhat.fincore.ledger.domain.JournalEntry;
import com.nguyencongnhat.fincore.ledger.domain.JournalEntryId;
import com.nguyencongnhat.fincore.ledger.domain.LedgerAccount;
import com.nguyencongnhat.fincore.ledger.domain.Posting;
import com.nguyencongnhat.fincore.ledger.domain.PostingDirection;
import java.time.Clock;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LedgerService
        implements ProvisionLedgerAccountUseCase,
                PostTestDepositUseCase,
                GetAccountBalanceUseCase,
                PostTransferUseCase {
    private final LedgerRepository ledger;
    private final RecordAuditUseCase auditRecorder;
    private final Clock clock;

    public LedgerService(LedgerRepository ledger, RecordAuditUseCase auditRecorder, Clock clock) {
        this.ledger = ledger;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void provisionWalletAccount(UUID walletId, Currency currency) {
        ledger.saveAccount(LedgerAccount.forWallet(walletId, currency, Instant.now(clock)));
    }

    @Override
    @Transactional
    public JournalView deposit(
            UUID walletId, Currency currency, long amount, String idempotencyKey) {
        if (amount <= 0) throw new IllegalArgumentException("deposit amount must be positive");
        JournalEntry existing = ledger.findJournalByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null) {
            if (!existing.referenceId().equals(walletId.toString())
                    || existing.postings().getFirst().amountMinor() != amount
                    || !existing.currency().equals(currency)) {
                throw new IdempotencyConflictException();
            }
            return toView(existing, walletId, existing.postings().getFirst().amountMinor());
        }

        LedgerAccount clearing =
                ledger.findPlatformClearingAccount(currency)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "platform clearing account is missing"));
        LedgerAccount walletAccount =
                ledger.findWalletAccount(walletId, currency)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "wallet ledger account is missing"));
        Instant now = Instant.now(clock);
        JournalEntry journal =
                new JournalEntry(
                        JournalEntryId.generate(),
                        "TEST_DEPOSIT",
                        walletId.toString(),
                        idempotencyKey,
                        "Local test deposit",
                        currency,
                        List.of(
                                Posting.create(clearing, PostingDirection.DEBIT, amount, now),
                                Posting.create(
                                        walletAccount, PostingDirection.CREDIT, amount, now)),
                        now,
                        now);
        JournalEntry saved = ledger.saveJournal(journal);
        auditRecorder.record(
                walletId.toString(),
                "WALLET",
                "LEDGER_JOURNAL_POSTED",
                "JOURNAL_ENTRY",
                saved.id().value().toString());
        return toView(saved, walletId, amount);
    }

    @Override
    @Transactional(readOnly = true)
    public BalanceView getWalletBalance(UUID walletId, Currency currency) {
        LedgerAccount account =
                ledger.findWalletAccount(walletId, currency)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "wallet ledger account is missing"));
        return new BalanceView(
                walletId,
                ledger.calculateBalance(account),
                currency.getCurrencyCode(),
                Instant.now(clock));
    }

    @Override
    @Transactional
    public TransferPostingView postTransfer(
            UUID transferId,
            UUID sourceWalletId,
            UUID destinationWalletId,
            long amountMinor,
            Currency currency) {
        List<LedgerAccount> accounts =
                ledger.lockWalletAccounts(sourceWalletId, destinationWalletId, currency);
        if (accounts.size() != 2) {
            throw new IllegalStateException("transfer ledger accounts are missing");
        }
        LedgerAccount source =
                accounts.stream()
                        .filter(account -> sourceWalletId.equals(account.ownerId()))
                        .findFirst()
                        .orElseThrow();
        LedgerAccount destination =
                accounts.stream()
                        .filter(account -> destinationWalletId.equals(account.ownerId()))
                        .findFirst()
                        .orElseThrow();
        if (ledger.calculateBalance(source) < amountMinor) {
            throw new InsufficientFundsException();
        }
        Instant now = Instant.now(clock);
        JournalEntry journal =
                new JournalEntry(
                        JournalEntryId.generate(),
                        "P2P_TRANSFER",
                        transferId.toString(),
                        "transfer:" + transferId,
                        "P2P wallet transfer",
                        currency,
                        List.of(
                                Posting.create(source, PostingDirection.DEBIT, amountMinor, now),
                                Posting.create(
                                        destination, PostingDirection.CREDIT, amountMinor, now)),
                        now,
                        now);
        return new TransferPostingView(ledger.saveJournal(journal).id().value());
    }

    private static JournalView toView(JournalEntry journal, UUID walletId, long amount) {
        return new JournalView(
                journal.id().value(),
                walletId,
                amount,
                journal.currency().getCurrencyCode(),
                "POSTED");
    }
}
