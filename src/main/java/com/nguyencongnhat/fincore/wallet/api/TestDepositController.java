package com.nguyencongnhat.fincore.wallet.api;

import com.nguyencongnhat.fincore.ledger.application.JournalView;
import com.nguyencongnhat.fincore.ledger.application.port.in.PostTestDepositUseCase;
import com.nguyencongnhat.fincore.wallet.application.port.in.GetWalletUseCase;
import com.nguyencongnhat.fincore.wallet.domain.Wallet;
import jakarta.validation.Valid;
import java.util.Currency;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile({"local", "test"})
@RequestMapping("/api/v1/wallets/{walletId}/test-deposits")
public class TestDepositController {
    private final GetWalletUseCase getWallet;
    private final PostTestDepositUseCase deposits;

    public TestDepositController(GetWalletUseCase getWallet, PostTestDepositUseCase deposits) {
        this.getWallet = getWallet;
        this.deposits = deposits;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    JournalResponse deposit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID walletId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TestDepositRequest request) {
        Wallet wallet = getWallet.getOwnedWallet(walletId, UUID.fromString(jwt.getSubject()));
        Currency requested = Currency.getInstance(request.currency().toUpperCase());
        if (!wallet.currency().equals(requested)) {
            throw new IllegalArgumentException("deposit currency must match wallet currency");
        }
        JournalView view =
                deposits.deposit(walletId, wallet.currency(), request.amount(), idempotencyKey);
        return new JournalResponse(
                view.journalEntryId(),
                view.walletId(),
                view.amount(),
                view.currency(),
                view.status());
    }
}
