package com.nguyencongnhat.fincore.identity.application.port.in;

import com.nguyencongnhat.fincore.identity.application.RegisteredUserView;
import com.nguyencongnhat.fincore.identity.application.command.RegisterUserCommand;

public interface RegisterUserUseCase {
    RegisteredUserView register(RegisterUserCommand command);
}
