package com.nguyencongnhat.fincore.payment.api;

import com.nguyencongnhat.fincore.ledger.application.InsufficientFundsException;
import com.nguyencongnhat.fincore.payment.application.CurrencyMismatchException;
import com.nguyencongnhat.fincore.payment.application.IdempotencyConflictException;
import com.nguyencongnhat.fincore.payment.application.TransferNotFoundException;
import com.nguyencongnhat.fincore.shared.api.ApiErrorResponse;
import com.nguyencongnhat.fincore.wallet.application.WalletNotFoundException;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.nguyencongnhat.fincore.payment")
public class TransferExceptionHandler {
    @ExceptionHandler({TransferNotFoundException.class, WalletNotFoundException.class})
    ResponseEntity<ApiErrorResponse> notFound(RuntimeException exception) {
        return error(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "resource was not found");
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    ResponseEntity<ApiErrorResponse> idempotency(IdempotencyConflictException exception) {
        return error(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT", exception.getMessage());
    }

    @ExceptionHandler(InsufficientFundsException.class)
    ResponseEntity<ApiErrorResponse> insufficient(InsufficientFundsException exception) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, "INSUFFICIENT_FUNDS", exception.getMessage());
    }

    @ExceptionHandler(CurrencyMismatchException.class)
    ResponseEntity<ApiErrorResponse> currency(CurrencyMismatchException exception) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, "CURRENCY_MISMATCH", exception.getMessage());
    }

    @ExceptionHandler({
        IllegalArgumentException.class,
        MethodArgumentNotValidException.class,
        MissingRequestHeaderException.class
    })
    ResponseEntity<ApiErrorResponse> invalid(Exception exception) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_TRANSFER", "transfer request is invalid");
    }

    private static ResponseEntity<ApiErrorResponse> error(
            HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(new ApiErrorResponse(code, message, Instant.now()));
    }
}
