package com.nguyencongnhat.fincore.identity.application;

public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException() {
        super("user was not found");
    }
}
