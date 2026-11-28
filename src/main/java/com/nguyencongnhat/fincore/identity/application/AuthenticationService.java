package com.nguyencongnhat.fincore.identity.application;

import com.nguyencongnhat.fincore.audit.application.port.in.RecordAuditUseCase;
import com.nguyencongnhat.fincore.identity.application.command.LoginCommand;
import com.nguyencongnhat.fincore.identity.application.command.RegisterUserCommand;
import com.nguyencongnhat.fincore.identity.application.port.in.GetCurrentUserUseCase;
import com.nguyencongnhat.fincore.identity.application.port.in.LoginUseCase;
import com.nguyencongnhat.fincore.identity.application.port.in.RegisterUserUseCase;
import com.nguyencongnhat.fincore.identity.application.port.out.PasswordHasher;
import com.nguyencongnhat.fincore.identity.application.port.out.TokenIssuer;
import com.nguyencongnhat.fincore.identity.application.port.out.UserRepository;
import com.nguyencongnhat.fincore.identity.domain.Email;
import com.nguyencongnhat.fincore.identity.domain.User;
import com.nguyencongnhat.fincore.identity.domain.UserId;
import com.nguyencongnhat.fincore.identity.domain.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthenticationService
        implements RegisterUserUseCase, LoginUseCase, GetCurrentUserUseCase {

    private final UserRepository users;
    private final PasswordHasher passwordHasher;
    private final TokenIssuer tokenIssuer;
    private final RecordAuditUseCase auditRecorder;
    private final Clock clock;

    public AuthenticationService(
            UserRepository users,
            PasswordHasher passwordHasher,
            TokenIssuer tokenIssuer,
            RecordAuditUseCase auditRecorder,
            Clock clock) {
        this.users = users;
        this.passwordHasher = passwordHasher;
        this.tokenIssuer = tokenIssuer;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RegisteredUserView register(RegisterUserCommand command) {
        validatePassword(command.password());
        Email email = new Email(command.email());
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyExistsException();
        }
        User user =
                users.save(
                        User.register(
                                email,
                                passwordHasher.hash(command.password()),
                                Instant.now(clock)));
        auditRecorder.record(
                user.id().value().toString(),
                "USER",
                "USER_REGISTERED",
                "USER",
                user.id().value().toString());
        return new RegisteredUserView(user.id().value(), user.email().value(), roleNames(user));
    }

    @Override
    @Transactional
    public AuthenticationView login(LoginCommand command) {
        User user =
                users.findByEmail(new Email(command.email()))
                        .orElseThrow(InvalidCredentialsException::new);
        if (!passwordHasher.matches(command.password(), user.passwordHash())) {
            throw new InvalidCredentialsException();
        }
        if (!user.canAuthenticate()) {
            throw new AccountLockedException();
        }
        TokenIssuer.IssuedToken token = tokenIssuer.issue(user);
        auditRecorder.record(
                user.id().value().toString(),
                "USER",
                "USER_LOGIN_SUCCEEDED",
                "USER",
                user.id().value().toString());
        return new AuthenticationView(token.value(), "Bearer", token.expiresInSeconds());
    }

    @Override
    @Transactional(readOnly = true)
    public CurrentUserView getCurrentUser(UUID userId) {
        User user = users.findById(new UserId(userId)).orElseThrow(UserNotFoundException::new);
        return new CurrentUserView(
                user.id().value(), user.email().value(), user.status().name(), roleNames(user));
    }

    private static Set<String> roleNames(User user) {
        return user.roles().stream().map(UserRole::name).collect(Collectors.toUnmodifiableSet());
    }

    private static void validatePassword(String password) {
        if (password == null
                || password.length() < 8
                || password.chars().noneMatch(Character::isUpperCase)
                || password.chars().noneMatch(Character::isLowerCase)
                || password.chars().noneMatch(Character::isDigit)) {
            throw new IllegalArgumentException(
                    "password must contain at least 8 characters, upper/lowercase letters and a digit");
        }
    }
}
