package com.nguyencongnhat.fincore.payout.api;

import com.nguyencongnhat.fincore.payout.application.PayoutNotFoundException;
import com.nguyencongnhat.fincore.shared.api.ApiErrorResponse;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.nguyencongnhat.fincore.payout")
public class PayoutExceptionHandler {
    @ExceptionHandler(PayoutNotFoundException.class)
    ResponseEntity<ApiErrorResponse> notFound(PayoutNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, "PAYOUT_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class})
    ResponseEntity<ApiErrorResponse> invalid(Exception e) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_PAYOUT_REQUEST", "payout request is invalid");
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<ApiErrorResponse> conflict(IllegalStateException e) {
        return error(HttpStatus.CONFLICT, "INVALID_PAYOUT_STATE", e.getMessage());
    }

    private static ResponseEntity<ApiErrorResponse> error(
            HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(new ApiErrorResponse(code, message, Instant.now()));
    }
}
