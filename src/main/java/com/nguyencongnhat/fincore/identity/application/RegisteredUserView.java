package com.nguyencongnhat.fincore.identity.application;

import java.util.Set;
import java.util.UUID;

public record RegisteredUserView(UUID userId, String email, Set<String> roles) {}
