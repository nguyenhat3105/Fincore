package com.nguyencongnhat.fincore.identity.api;

import java.time.Instant;

public record ApiErrorResponse(String code, String message, Instant timestamp) {}
