package com.nguyencongnhat.fincore.identity.api;

import com.nguyencongnhat.fincore.identity.application.CurrentUserView;
import com.nguyencongnhat.fincore.identity.application.port.in.GetCurrentUserUseCase;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private final GetCurrentUserUseCase getCurrentUser;

    public UserController(GetCurrentUserUseCase getCurrentUser) {
        this.getCurrentUser = getCurrentUser;
    }

    @GetMapping("/me")
    CurrentUserResponse me(@AuthenticationPrincipal Jwt jwt) {
        CurrentUserView view = getCurrentUser.getCurrentUser(UUID.fromString(jwt.getSubject()));
        return new CurrentUserResponse(view.id(), view.email(), view.status(), view.roles());
    }
}
