package com.nguyencongnhat.fincore.identity.api;

import com.nguyencongnhat.fincore.identity.application.AuthenticationView;
import com.nguyencongnhat.fincore.identity.application.RegisteredUserView;
import com.nguyencongnhat.fincore.identity.application.command.LoginCommand;
import com.nguyencongnhat.fincore.identity.application.command.RegisterUserCommand;
import com.nguyencongnhat.fincore.identity.application.port.in.LoginUseCase;
import com.nguyencongnhat.fincore.identity.application.port.in.RegisterUserUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthenticationController {
    private final RegisterUserUseCase registerUser;
    private final LoginUseCase login;

    public AuthenticationController(RegisterUserUseCase registerUser, LoginUseCase login) {
        this.registerUser = registerUser;
        this.login = login;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    RegisteredUserResponse register(@Valid @RequestBody RegisterRequest request) {
        RegisteredUserView view =
                registerUser.register(new RegisterUserCommand(request.email(), request.password()));
        return new RegisteredUserResponse(view.userId(), view.email(), view.roles());
    }

    @PostMapping("/login")
    AuthenticationResponse login(@Valid @RequestBody LoginRequest request) {
        AuthenticationView view =
                login.login(new LoginCommand(request.email(), request.password()));
        return new AuthenticationResponse(view.accessToken(), view.tokenType(), view.expiresIn());
    }
}
