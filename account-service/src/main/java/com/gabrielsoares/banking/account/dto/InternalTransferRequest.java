package com.gabrielsoares.banking.account.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record InternalTransferRequest(
        @NotNull(message = "Conta de origem é obrigatória")
        UUID sourceAccountId,

        @NotNull(message = "Conta de destino é obrigatória")
        UUID destinationAccountId,

        @NotNull(message = "Valor é obrigatório")
        @DecimalMin(value = "0.01", message = "Valor deve ser maior que zero")
        BigDecimal amount
) {
}
