package com.gabrielsoares.banking.common.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionEvent(
        UUID transactionId,
        UUID customerId,
        UUID sourceAccountId,
        UUID destinationAccountId,
        String type,
        BigDecimal amount,
        String description,
        Instant occurredAt
) {
}
