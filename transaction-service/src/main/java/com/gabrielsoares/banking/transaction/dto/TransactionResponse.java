package com.gabrielsoares.banking.transaction.dto;

import com.gabrielsoares.banking.transaction.domain.entity.Transaction;
import com.gabrielsoares.banking.transaction.domain.enums.TransactionStatus;
import com.gabrielsoares.banking.transaction.domain.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        UUID accountId,
        UUID counterpartyAccountId,
        TransactionType type,
        TransactionStatus status,
        BigDecimal amount,
        String description,
        Instant createdAt
) {
    public static TransactionResponse from(Transaction tx) {
        return new TransactionResponse(
                tx.getId(),
                tx.getAccountId(),
                tx.getCounterpartyAccountId(),
                tx.getType(),
                tx.getStatus(),
                tx.getAmount(),
                tx.getDescription(),
                tx.getCreatedAt()
        );
    }
}
