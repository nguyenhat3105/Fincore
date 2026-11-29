package com.nguyencongnhat.fincore.settlement.api;

import com.nguyencongnhat.fincore.settlement.application.SettlementBatchView;
import com.nguyencongnhat.fincore.settlement.application.SettlementItemView;
import com.nguyencongnhat.fincore.settlement.application.port.in.CloseSettlementBatchUseCase;
import com.nguyencongnhat.fincore.settlement.application.port.in.CreateSettlementBatchUseCase;
import com.nguyencongnhat.fincore.settlement.application.port.in.GetSettlementBatchUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/settlement-batches")
public class SettlementController {
    private final CreateSettlementBatchUseCase createBatch;
    private final CloseSettlementBatchUseCase closeBatch;
    private final GetSettlementBatchUseCase getBatch;

    public SettlementController(
            CreateSettlementBatchUseCase createBatch,
            CloseSettlementBatchUseCase closeBatch,
            GetSettlementBatchUseCase getBatch) {
        this.createBatch = createBatch;
        this.closeBatch = closeBatch;
        this.getBatch = getBatch;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SettlementBatchResponse create(@Valid @RequestBody CreateSettlementBatchRequest request) {
        return response(createBatch.create(request.currency(), request.maxItems()));
    }

    @PostMapping("/{batchId}/close")
    SettlementBatchResponse close(@PathVariable UUID batchId) {
        return response(closeBatch.close(batchId));
    }

    @GetMapping("/{batchId}")
    SettlementBatchResponse get(@PathVariable UUID batchId) {
        return response(getBatch.get(batchId));
    }

    @GetMapping
    List<SettlementBatchResponse> list(@RequestParam(defaultValue = "20") int limit) {
        return getBatch.list(limit).stream().map(SettlementController::response).toList();
    }

    @GetMapping("/{batchId}/items")
    List<SettlementItemResponse> items(@PathVariable UUID batchId) {
        return getBatch.items(batchId).stream().map(SettlementController::response).toList();
    }

    private static SettlementBatchResponse response(SettlementBatchView view) {
        return new SettlementBatchResponse(
                view.id(),
                view.batchReference(),
                view.currency(),
                view.status(),
                view.itemCount(),
                view.totalAmount(),
                view.createdAt(),
                view.closedAt());
    }

    private static SettlementItemResponse response(SettlementItemView view) {
        return new SettlementItemResponse(
                view.id(),
                view.transferId(),
                view.batchId(),
                view.sourceWalletId(),
                view.destinationWalletId(),
                view.amount(),
                view.currency(),
                view.status(),
                view.occurredAt());
    }
}
