package com.nguyencongnhat.fincore.identity.application.port.in;

import com.nguyencongnhat.fincore.identity.application.CurrentUserView;
import java.util.UUID;

public interface GetCurrentUserUseCase {
    CurrentUserView getCurrentUser(UUID userId);
}
