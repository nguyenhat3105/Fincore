package com.nguyencongnhat.fincore.settlement.api;

import com.nguyencongnhat.fincore.settlement.application.NoPendingSettlementItemsException;
import com.nguyencongnhat.fincore.settlement.application.SettlementBatchNotFoundException;
import com.nguyencongnhat.fincore.shared.api.ApiErrorResponse;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.nguyencongnhat.fincore.settlement")
public class SettlementExceptionHandler {
    @ExceptionHandler(SettlementBatchNotFoundException.class)
    ResponseEntity<ApiErrorResponse> notFound(SettlementBatchNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, "SETTLEMENT_BATCH_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(NoPendingSettlementItemsException.class)
    ResponseEntity<ApiErrorResponse> noItems(NoPendingSettlementItemsException exception) {
        return error(HttpStatus.CONFLICT, "NO_PENDING_SETTLEMENT_ITEMS", exception.getMessage());
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class})
    ResponseEntity<ApiErrorResponse> invalid(Exception exception) {
        return error(
                HttpStatus.BAD_REQUEST,
                "INVALID_SETTLEMENT_REQUEST",
                "settlement request is invalid");
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<ApiErrorResponse> state(IllegalStateException exception) {
        return error(HttpStatus.CONFLICT, "INVALID_SETTLEMENT_STATE", exception.getMessage());
    }

    private static ResponseEntity<ApiErrorResponse> error(
            HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(new ApiErrorResponse(code, message, Instant.now()));
    }
}
