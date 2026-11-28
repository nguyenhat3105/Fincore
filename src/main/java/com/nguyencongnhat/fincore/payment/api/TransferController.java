package com.nguyencongnhat.fincore.payment.api;

import com.nguyencongnhat.fincore.payment.application.TransferView;
import com.nguyencongnhat.fincore.payment.application.command.CreateTransferCommand;
import com.nguyencongnhat.fincore.payment.application.port.in.CreateTransferUseCase;
import com.nguyencongnhat.fincore.payment.application.port.in.GetTransferUseCase;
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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {
    private final CreateTransferUseCase createTransfer;
    private final GetTransferUseCase getTransfer;

    public TransferController(
            CreateTransferUseCase createTransfer, GetTransferUseCase getTransfer) {
        this.createTransfer = createTransfer;
        this.getTransfer = getTransfer;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TransferResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateTransferRequest request) {
        TransferView view =
                createTransfer.create(
                        new CreateTransferCommand(
                                UUID.fromString(jwt.getSubject()),
                                request.sourceWalletId(),
                                request.destinationWalletId(),
                                request.amount(),
                                request.currency(),
                                idempotencyKey));
        return response(view);
    }

    @GetMapping("/{transferId}")
    TransferResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID transferId) {
        return response(getTransfer.getOwned(transferId, UUID.fromString(jwt.getSubject())));
    }

    @GetMapping
    List<TransferResponse> list(
            @AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "20") int limit) {
        return getTransfer.list(UUID.fromString(jwt.getSubject()), limit).stream()
                .map(TransferController::response)
                .toList();
    }

    private static TransferResponse response(TransferView view) {
        return new TransferResponse(
                view.id(),
                view.sourceWalletId(),
                view.destinationWalletId(),
                view.amount(),
                view.currency(),
                view.status(),
                view.journalEntryId(),
                view.createdAt(),
                view.completedAt());
    }
}
