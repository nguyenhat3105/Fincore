package com.nguyencongnhat.fincore.identity.application;

public class EmailAlreadyExistsException extends RuntimeException {
    public EmailAlreadyExistsException() {
        super("email is already registered");
    }
}
