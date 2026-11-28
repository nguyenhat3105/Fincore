package com.nguyencongnhat.fincore.payment.application.port.in;

import com.nguyencongnhat.fincore.payment.application.TransferView;
import com.nguyencongnhat.fincore.payment.application.command.CreateTransferCommand;

public interface CreateTransferUseCase {
    TransferView create(CreateTransferCommand command);
}
