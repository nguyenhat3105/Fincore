package com.nguyencongnhat.fincore.identity.application;

import java.util.Set;
import java.util.UUID;

public record CurrentUserView(UUID id, String email, String status, Set<String> roles) {}
