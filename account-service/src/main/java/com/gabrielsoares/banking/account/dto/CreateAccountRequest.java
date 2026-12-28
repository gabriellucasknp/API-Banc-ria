package com.gabrielsoares.banking.account.dto;

import com.gabrielsoares.banking.account.domain.enums.AccountType;
import jakarta.validation.constraints.NotNull;

public record CreateAccountRequest(
        @NotNull(message = "Tipo da conta é obrigatório")
        AccountType type
) {
}
