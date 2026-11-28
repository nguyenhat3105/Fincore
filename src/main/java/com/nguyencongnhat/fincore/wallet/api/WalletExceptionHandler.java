package com.nguyencongnhat.fincore.wallet.api;

import com.nguyencongnhat.fincore.ledger.application.IdempotencyConflictException;
import com.nguyencongnhat.fincore.shared.api.ApiErrorResponse;
import com.nguyencongnhat.fincore.wallet.application.WalletAlreadyExistsException;
import com.nguyencongnhat.fincore.wallet.application.WalletNotFoundException;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.nguyencongnhat.fincore.wallet")
public class WalletExceptionHandler {
    @ExceptionHandler(WalletAlreadyExistsException.class)
    ResponseEntity<ApiErrorResponse> conflict(WalletAlreadyExistsException exception) {
        return error(HttpStatus.CONFLICT, "WALLET_ALREADY_EXISTS", exception.getMessage());
    }

    @ExceptionHandler(WalletNotFoundException.class)
    ResponseEntity<ApiErrorResponse> notFound(WalletNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    ResponseEntity<ApiErrorResponse> idempotencyConflict(IdempotencyConflictException exception) {
        return error(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT", exception.getMessage());
    }

    @ExceptionHandler({
        IllegalArgumentException.class,
        MethodArgumentNotValidException.class,
        MissingRequestHeaderException.class
    })
    ResponseEntity<ApiErrorResponse> invalid(Exception exception) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "request validation failed");
    }

    private static ResponseEntity<ApiErrorResponse> error(
            HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(new ApiErrorResponse(code, message, Instant.now()));
    }
}
