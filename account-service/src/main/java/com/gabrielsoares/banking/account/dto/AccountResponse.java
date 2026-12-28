package com.gabrielsoares.banking.account.dto;

import com.gabrielsoares.banking.account.domain.entity.Account;
import com.gabrielsoares.banking.account.domain.enums.AccountStatus;
import com.gabrielsoares.banking.account.domain.enums.AccountType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        UUID customerId,
        String agency,
        String accountNumber,
        AccountType type,
        AccountStatus status,
        BigDecimal balance,
        Instant createdAt,
        Instant updatedAt
) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getCustomerId(),
                account.getAgency(),
                account.getAccountNumber(),
                account.getType(),
                account.getStatus(),
                account.getBalance(),
                account.getCreatedAt(),
                account.getUpdatedAt()
        );
    }
}
