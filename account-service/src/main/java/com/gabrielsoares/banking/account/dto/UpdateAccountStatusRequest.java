package com.gabrielsoares.banking.account.dto;

import com.gabrielsoares.banking.account.domain.enums.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateAccountStatusRequest(
        @NotNull(message = "Novo status é obrigatório")
        AccountStatus status
) {
}
