package com.nguyencongnhat.fincore.payout.api;

import com.nguyencongnhat.fincore.payout.application.PayoutAttemptView;
import com.nguyencongnhat.fincore.payout.application.PayoutView;
import com.nguyencongnhat.fincore.payout.application.port.in.GetPayoutUseCase;
import com.nguyencongnhat.fincore.payout.application.port.in.RetryPayoutUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/payouts")
public class PayoutController {
    private final GetPayoutUseCase getPayout;
    private final RetryPayoutUseCase retryPayout;

    public PayoutController(GetPayoutUseCase getPayout, RetryPayoutUseCase retryPayout) {
        this.getPayout = getPayout;
        this.retryPayout = retryPayout;
    }

    @GetMapping
    List<PayoutResponse> list(@RequestParam(defaultValue = "20") int limit) {
        return getPayout.list(limit).stream().map(PayoutController::response).toList();
    }

    @GetMapping("/{id}")
    PayoutResponse get(@PathVariable UUID id) {
        return response(getPayout.get(id));
    }

    @GetMapping("/{id}/attempts")
    List<PayoutAttemptView> attempts(@PathVariable UUID id) {
        return getPayout.attempts(id);
    }

    @PostMapping("/{id}/retry")
    PayoutResponse retry(@PathVariable UUID id, @Valid @RequestBody RetryPayoutRequest request) {
        return response(retryPayout.retry(id, request.reason()));
    }

    private static PayoutResponse response(PayoutView v) {
        return new PayoutResponse(
                v.id(),
                v.settlementBatchId(),
                v.amount(),
                v.currency(),
                v.status(),
                v.provider(),
                v.providerReference(),
                v.attemptCount(),
                v.nextAttemptAt(),
                v.failureCode(),
                v.failureMessage(),
                v.createdAt(),
                v.processedAt());
    }
}
