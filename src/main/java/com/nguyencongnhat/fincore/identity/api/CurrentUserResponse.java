package com.nguyencongnhat.fincore.identity.api;

import java.util.Set;
import java.util.UUID;

public record CurrentUserResponse(UUID id, String email, String status, Set<String> roles) {}
