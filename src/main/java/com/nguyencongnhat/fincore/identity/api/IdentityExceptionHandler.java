package com.nguyencongnhat.fincore.identity.api;

import com.nguyencongnhat.fincore.identity.application.AccountLockedException;
import com.nguyencongnhat.fincore.identity.application.EmailAlreadyExistsException;
import com.nguyencongnhat.fincore.identity.application.InvalidCredentialsException;
import com.nguyencongnhat.fincore.identity.application.UserNotFoundException;
import com.nguyencongnhat.fincore.shared.api.ApiErrorResponse;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.nguyencongnhat.fincore.identity")
public class IdentityExceptionHandler {
    @ExceptionHandler(EmailAlreadyExistsException.class)
    ResponseEntity<ApiErrorResponse> duplicateEmail(EmailAlreadyExistsException exception) {
        return error(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", exception.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<ApiErrorResponse> invalidCredentials(InvalidCredentialsException exception) {
        return error(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", exception.getMessage());
    }

    @ExceptionHandler(AccountLockedException.class)
    ResponseEntity<ApiErrorResponse> locked(AccountLockedException exception) {
        return error(HttpStatus.LOCKED, "ACCOUNT_NOT_ACTIVE", exception.getMessage());
    }

    @ExceptionHandler(UserNotFoundException.class)
    ResponseEntity<ApiErrorResponse> notFound(UserNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, IllegalArgumentException.class})
    ResponseEntity<ApiErrorResponse> badRequest(Exception exception) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "request validation failed");
    }

    private static ResponseEntity<ApiErrorResponse> error(
            HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(new ApiErrorResponse(code, message, Instant.now()));
    }
}
