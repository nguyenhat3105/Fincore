package com.nguyencongnhat.fincore.identity.api;

import java.util.Set;
import java.util.UUID;

public record RegisteredUserResponse(UUID userId, String email, Set<String> roles) {}
