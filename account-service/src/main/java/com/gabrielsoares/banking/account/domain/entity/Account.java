package com.gabrielsoares.banking.account.domain.entity;

import com.gabrielsoares.banking.account.domain.enums.AccountStatus;
import com.gabrielsoares.banking.account.domain.enums.AccountType;
import com.gabrielsoares.banking.common.exception.AccountInactiveException;
import com.gabrielsoares.banking.common.exception.InsufficientFundsException;
import com.gabrielsoares.banking.common.exception.InvalidOperationException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "agency", nullable = false, length = 10)
    private String agency;

    @Column(name = "account_number", nullable = false, unique = true, length = 20)
    private String accountNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private AccountType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AccountStatus status;

    @Column(name = "balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Account() {
    }

    public Account(UUID customerId, String agency, String accountNumber, AccountType type) {
        this.customerId = customerId;
        this.agency = agency;
        this.accountNumber = accountNumber;
        this.type = type;
        this.status = AccountStatus.ACTIVE;
        this.balance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void credit(BigDecimal amount) {
        ensureActive();
        validatePositiveAmount(amount);
        this.balance = this.balance.add(amount.setScale(2, RoundingMode.HALF_UP));
    }

    public void debit(BigDecimal amount) {
        ensureActive();
        validatePositiveAmount(amount);
        BigDecimal normalized = amount.setScale(2, RoundingMode.HALF_UP);
        if (this.balance.compareTo(normalized) < 0) {
            throw new InsufficientFundsException("Saldo insuficiente para realizar a operação");
        }
        this.balance = this.balance.subtract(normalized);
    }

    public void updateStatus(AccountStatus newStatus) {
        if (this.status == AccountStatus.CLOSED) {
            throw new InvalidOperationException("Conta encerrada não pode ter o status alterado");
        }
        if (newStatus == AccountStatus.CLOSED && this.balance.compareTo(BigDecimal.ZERO) != 0) {
            throw new InvalidOperationException("Não é possível encerrar uma conta com saldo diferente de zero");
        }
        this.status = newStatus;
    }

    private void ensureActive() {
        if (this.status != AccountStatus.ACTIVE) {
            throw new AccountInactiveException("A conta não está ativa para movimentações");
        }
    }

    private void validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidOperationException("O valor da operação deve ser maior que zero");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getAgency() {
        return agency;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public AccountType getType() {
        return type;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
