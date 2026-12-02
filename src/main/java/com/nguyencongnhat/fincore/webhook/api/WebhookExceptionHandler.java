package com.nguyencongnhat.fincore.webhook.api;

import com.nguyencongnhat.fincore.shared.api.ApiErrorResponse;
import com.nguyencongnhat.fincore.webhook.application.WebhookNotFoundException;
import java.time.Instant;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(basePackages = "com.nguyencongnhat.fincore.webhook")
public class WebhookExceptionHandler {
    @ExceptionHandler(WebhookNotFoundException.class)
    ResponseEntity<ApiErrorResponse> missing(Exception e) {
        return error(HttpStatus.NOT_FOUND, "WEBHOOK_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class})
    ResponseEntity<ApiErrorResponse> invalid(Exception e) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_REQUEST", e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<ApiErrorResponse> conflict(Exception e) {
        return error(HttpStatus.CONFLICT, "INVALID_WEBHOOK_STATE", e.getMessage());
    }

    private static ResponseEntity<ApiErrorResponse> error(
            HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(new ApiErrorResponse(code, message, Instant.now()));
    }
}
