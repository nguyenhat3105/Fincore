package com.nguyencongnhat.fincore.identity.api;

public record AuthenticationResponse(String accessToken, String tokenType, long expiresIn) {}
