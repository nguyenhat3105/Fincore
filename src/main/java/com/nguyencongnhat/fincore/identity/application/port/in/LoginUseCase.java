package com.nguyencongnhat.fincore.identity.application.port.in;

import com.nguyencongnhat.fincore.identity.application.AuthenticationView;
import com.nguyencongnhat.fincore.identity.application.command.LoginCommand;

public interface LoginUseCase {
    AuthenticationView login(LoginCommand command);
}
