package com.gabrielsoares.banking.transaction.client;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountSummary(
        UUID id,
        UUID customerId,
        String agency,
        String accountNumber,
        String type,
        String status,
        BigDecimal balance
) {
}
