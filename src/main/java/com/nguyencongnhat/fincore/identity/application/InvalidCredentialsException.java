package com.nguyencongnhat.fincore.identity.application;

public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("email or password is invalid");
    }
}
