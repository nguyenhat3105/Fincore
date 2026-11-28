package com.nguyencongnhat.fincore.wallet.api;

import com.nguyencongnhat.fincore.ledger.application.BalanceView;
import com.nguyencongnhat.fincore.ledger.application.port.in.GetAccountBalanceUseCase;
import com.nguyencongnhat.fincore.wallet.application.WalletView;
import com.nguyencongnhat.fincore.wallet.application.port.in.CreateWalletUseCase;
import com.nguyencongnhat.fincore.wallet.application.port.in.GetWalletUseCase;
import com.nguyencongnhat.fincore.wallet.domain.Wallet;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {
    private final CreateWalletUseCase createWallet;
    private final GetWalletUseCase getWallet;
    private final GetAccountBalanceUseCase getBalance;

    public WalletController(
            CreateWalletUseCase createWallet,
            GetWalletUseCase getWallet,
            GetAccountBalanceUseCase getBalance) {
        this.createWallet = createWallet;
        this.getWallet = getWallet;
        this.getBalance = getBalance;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    WalletResponse create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateWalletRequest request) {
        return response(createWallet.create(UUID.fromString(jwt.getSubject()), request.currency()));
    }

    @GetMapping
    List<WalletResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return getWallet.list(UUID.fromString(jwt.getSubject())).stream()
                .map(WalletController::response)
                .toList();
    }

    @GetMapping("/{walletId}")
    WalletResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID walletId) {
        Wallet wallet = getWallet.getOwnedWallet(walletId, UUID.fromString(jwt.getSubject()));
        return new WalletResponse(
                wallet.id().value(),
                wallet.ownerId(),
                wallet.currency().getCurrencyCode(),
                wallet.status().name());
    }

    @GetMapping("/{walletId}/balance")
    BalanceResponse balance(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID walletId) {
        Wallet wallet = getWallet.getOwnedWallet(walletId, UUID.fromString(jwt.getSubject()));
        BalanceView balance = getBalance.getWalletBalance(walletId, wallet.currency());
        return new BalanceResponse(
                balance.walletId(), balance.amount(), balance.currency(), balance.asOf());
    }

    private static WalletResponse response(WalletView view) {
        return new WalletResponse(view.id(), view.ownerId(), view.currency(), view.status());
    }
}
