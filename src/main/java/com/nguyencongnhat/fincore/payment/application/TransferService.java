package com.nguyencongnhat.fincore.payment.application;

import com.nguyencongnhat.fincore.audit.application.port.in.RecordAuditUseCase;
import com.nguyencongnhat.fincore.ledger.application.TransferPostingView;
import com.nguyencongnhat.fincore.ledger.application.port.in.PostTransferUseCase;
import com.nguyencongnhat.fincore.payment.application.command.CreateTransferCommand;
import com.nguyencongnhat.fincore.payment.application.port.in.CreateTransferUseCase;
import com.nguyencongnhat.fincore.payment.application.port.in.GetTransferUseCase;
import com.nguyencongnhat.fincore.payment.application.port.out.OutboxEventRecorder;
import com.nguyencongnhat.fincore.payment.application.port.out.TransferRepository;
import com.nguyencongnhat.fincore.payment.domain.Transfer;
import com.nguyencongnhat.fincore.wallet.application.port.in.GetWalletUseCase;
import com.nguyencongnhat.fincore.wallet.domain.Wallet;
import com.nguyencongnhat.fincore.wallet.domain.WalletStatus;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Currency;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService implements CreateTransferUseCase, GetTransferUseCase {
    private final TransferRepository transfers;
    private final GetWalletUseCase wallets;
    private final PostTransferUseCase ledger;
    private final OutboxEventRecorder outbox;
    private final RecordAuditUseCase audit;
    private final Clock clock;
    private final Counter completed;
    private final Counter failed;
    private final Timer duration;

    public TransferService(
            TransferRepository transfers,
            GetWalletUseCase wallets,
            PostTransferUseCase ledger,
            OutboxEventRecorder outbox,
            RecordAuditUseCase audit,
            Clock clock,
            MeterRegistry registry) {
        this.transfers = transfers;
        this.wallets = wallets;
        this.ledger = ledger;
        this.outbox = outbox;
        this.audit = audit;
        this.clock = clock;
        this.completed = registry.counter("fincore.transfer.completed");
        this.failed = registry.counter("fincore.transfer.failed");
        this.duration = registry.timer("fincore.transfer.duration");
    }

    @Override
    @Transactional
    public TransferView create(CreateTransferCommand command) {
        Timer.Sample sample = Timer.start();
        try {
            TransferView result = createTransfer(command);
            completed.increment();
            return result;
        } catch (RuntimeException exception) {
            failed.increment();
            throw exception;
        } finally {
            sample.stop(duration);
        }
    }

    private TransferView createTransfer(CreateTransferCommand command) {
        Currency currency = Currency.getInstance(command.currency().strip().toUpperCase());
        String fingerprint = fingerprint(command, currency);
        Transfer existing =
                transfers
                        .findByRequesterAndIdempotencyKey(
                                command.requestedBy(), command.idempotencyKey())
                        .orElse(null);
        if (existing != null) {
            if (!existing.requestFingerprint().equals(fingerprint)) {
                throw new IdempotencyConflictException();
            }
            return view(existing);
        }

        Wallet source = wallets.getOwnedWallet(command.sourceWalletId(), command.requestedBy());
        Wallet destination = wallets.getWallet(command.destinationWalletId());
        validateWallets(source, destination, currency);
        Instant now = Instant.now(clock);
        Transfer pending =
                transfers.insert(
                        Transfer.pending(
                                command.requestedBy(),
                                source.id().value(),
                                destination.id().value(),
                                command.amount(),
                                currency,
                                command.idempotencyKey(),
                                fingerprint,
                                now));
        TransferPostingView posting =
                ledger.postTransfer(
                        pending.id().value(),
                        pending.sourceWalletId(),
                        pending.destinationWalletId(),
                        pending.amountMinor(),
                        pending.currency());
        Transfer completed =
                transfers.complete(pending.complete(posting.journalEntryId(), Instant.now(clock)));
        outbox.recordTransferCompleted(completed);
        audit.record(
                command.requestedBy().toString(),
                "USER",
                "TRANSFER_COMPLETED",
                "TRANSFER",
                completed.id().value().toString());
        return view(completed);
    }

    @Override
    @Transactional(readOnly = true)
    public TransferView getOwned(UUID transferId, UUID requestedBy) {
        return transfers
                .findById(transferId)
                .filter(transfer -> transfer.requestedBy().equals(requestedBy))
                .map(TransferService::view)
                .orElseThrow(TransferNotFoundException::new);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransferView> list(UUID requestedBy, int limit) {
        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException("transfer list limit must be between 1 and 100");
        }
        return transfers.findRecentByRequester(requestedBy, limit).stream()
                .map(TransferService::view)
                .toList();
    }

    private static void validateWallets(Wallet source, Wallet destination, Currency currency) {
        if (source.status() != WalletStatus.ACTIVE || destination.status() != WalletStatus.ACTIVE) {
            throw new IllegalArgumentException("both wallets must be active");
        }
        if (!source.currency().equals(currency) || !destination.currency().equals(currency)) {
            throw new CurrencyMismatchException();
        }
    }

    private static String fingerprint(CreateTransferCommand command, Currency currency) {
        String canonical =
                command.sourceWalletId()
                        + "|"
                        + command.destinationWalletId()
                        + "|"
                        + command.amount()
                        + "|"
                        + currency.getCurrencyCode();
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static TransferView view(Transfer transfer) {
        return new TransferView(
                transfer.id().value(),
                transfer.sourceWalletId(),
                transfer.destinationWalletId(),
                transfer.amountMinor(),
                transfer.currency().getCurrencyCode(),
                transfer.status().name(),
                transfer.journalEntryId(),
                transfer.createdAt(),
                transfer.completedAt());
    }
}
