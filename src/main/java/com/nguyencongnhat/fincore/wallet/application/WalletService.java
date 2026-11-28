package com.nguyencongnhat.fincore.wallet.application;

import com.nguyencongnhat.fincore.audit.application.port.in.RecordAuditUseCase;
import com.nguyencongnhat.fincore.ledger.application.port.in.ProvisionLedgerAccountUseCase;
import com.nguyencongnhat.fincore.wallet.application.port.in.CreateWalletUseCase;
import com.nguyencongnhat.fincore.wallet.application.port.in.GetWalletUseCase;
import com.nguyencongnhat.fincore.wallet.application.port.out.WalletRepository;
import com.nguyencongnhat.fincore.wallet.domain.Wallet;
import java.time.Clock;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService implements CreateWalletUseCase, GetWalletUseCase {
    private final WalletRepository wallets;
    private final ProvisionLedgerAccountUseCase ledgerAccountProvisioner;
    private final RecordAuditUseCase auditRecorder;
    private final Clock clock;

    public WalletService(
            WalletRepository wallets,
            ProvisionLedgerAccountUseCase ledgerAccountProvisioner,
            RecordAuditUseCase auditRecorder,
            Clock clock) {
        this.wallets = wallets;
        this.ledgerAccountProvisioner = ledgerAccountProvisioner;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public WalletView create(UUID ownerId, String currencyCode) {
        Currency currency = parseCurrency(currencyCode);
        if (wallets.existsByOwnerAndCurrency(ownerId, currency)) {
            throw new WalletAlreadyExistsException();
        }
        try {
            Wallet wallet = wallets.save(Wallet.create(ownerId, currency, Instant.now(clock)));
            ledgerAccountProvisioner.provisionWalletAccount(wallet.id().value(), currency);
            auditRecorder.record(
                    ownerId.toString(),
                    "USER",
                    "WALLET_CREATED",
                    "WALLET",
                    wallet.id().value().toString());
            return toView(wallet);
        } catch (DataIntegrityViolationException exception) {
            throw new WalletAlreadyExistsException();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Wallet getOwnedWallet(UUID walletId, UUID ownerId) {
        return wallets.findById(walletId)
                .filter(wallet -> wallet.ownerId().equals(ownerId))
                .orElseThrow(WalletNotFoundException::new);
    }

    @Override
    @Transactional(readOnly = true)
    public Wallet getWallet(UUID walletId) {
        return wallets.findById(walletId).orElseThrow(WalletNotFoundException::new);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WalletView> list(UUID ownerId) {
        return wallets.findAllByOwnerId(ownerId).stream().map(WalletService::toView).toList();
    }

    private static WalletView toView(Wallet wallet) {
        return new WalletView(
                wallet.id().value(),
                wallet.ownerId(),
                wallet.currency().getCurrencyCode(),
                wallet.status().name());
    }

    private static Currency parseCurrency(String code) {
        try {
            return Currency.getInstance(code == null ? "" : code.strip().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("currency must be a valid ISO 4217 code");
        }
    }
}
