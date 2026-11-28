package com.nguyencongnhat.fincore.identity.application;

public record AuthenticationView(String accessToken, String tokenType, long expiresIn) {}
