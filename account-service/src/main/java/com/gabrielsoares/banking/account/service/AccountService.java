package com.gabrielsoares.banking.account.service;

import com.gabrielsoares.banking.account.domain.entity.Account;
import com.gabrielsoares.banking.account.domain.enums.AccountStatus;
import com.gabrielsoares.banking.account.dto.AccountResponse;
import com.gabrielsoares.banking.account.dto.BalanceResponse;
import com.gabrielsoares.banking.account.dto.CreateAccountRequest;
import com.gabrielsoares.banking.account.dto.InternalTransferRequest;
import com.gabrielsoares.banking.account.repository.AccountRepository;
import com.gabrielsoares.banking.account.security.AuthenticatedUser;
import com.gabrielsoares.banking.common.exception.InvalidOperationException;
import com.gabrielsoares.banking.common.exception.ResourceNotFoundException;
import com.gabrielsoares.banking.common.exception.UnauthorizedAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AccountService {

    private static final String DEFAULT_AGENCY = "0001";
    private final AccountRepository accountRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Transactional
    public AccountResponse createAccount(UUID customerId, CreateAccountRequest request) {
        String accountNumber = generateUniqueAccountNumber();
        Account account = new Account(customerId, DEFAULT_AGENCY, accountNumber, request.type());
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listMyAccounts(UUID customerId) {
        return accountRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getById(UUID accountId, AuthenticatedUser user) {
        Account account = findOrThrow(accountId);
        verifyOwnership(account, user);
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public AccountResponse getByIdInternal(UUID accountId) {
        return AccountResponse.from(findOrThrow(accountId));
    }

    @Transactional(readOnly = true)
    public BalanceResponse getBalance(UUID accountId, AuthenticatedUser user) {
        Account account = findOrThrow(accountId);
        verifyOwnership(account, user);
        return new BalanceResponse(account.getId(), account.getAccountNumber(), account.getBalance(), Instant.now());
    }

    @Transactional
    public AccountResponse updateStatus(UUID accountId, AccountStatus status, AuthenticatedUser user) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));
        verifyOwnership(account, user);
        account.updateStatus(status);
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional
    public AccountResponse credit(UUID accountId, BigDecimal amount) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));
        account.credit(amount);
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional
    public AccountResponse debit(UUID accountId, BigDecimal amount) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));
        account.debit(amount);
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional
    public void transfer(InternalTransferRequest request) {
        if (request.sourceAccountId().equals(request.destinationAccountId())) {
            throw new InvalidOperationException("A conta de origem e destino não podem ser iguais");
        }

        // Lock in deterministic UUID order to prevent deadlocks under concurrent transfers
        UUID firstLockId = request.sourceAccountId().compareTo(request.destinationAccountId()) < 0
                ? request.sourceAccountId()
                : request.destinationAccountId();
        UUID secondLockId = firstLockId.equals(request.sourceAccountId())
                ? request.destinationAccountId()
                : request.sourceAccountId();

        Account first = accountRepository.findByIdForUpdate(firstLockId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada: " + firstLockId));
        Account second = accountRepository.findByIdForUpdate(secondLockId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada: " + secondLockId));

        Account source = first.getId().equals(request.sourceAccountId()) ? first : second;
        Account destination = first.getId().equals(request.destinationAccountId()) ? first : second;

        source.debit(request.amount());
        destination.credit(request.amount());

        accountRepository.save(source);
        accountRepository.save(destination);
    }

    private Account findOrThrow(UUID accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));
    }

    private void verifyOwnership(Account account, AuthenticatedUser user) {
        if (!user.isAdmin() && !account.getCustomerId().equals(user.customerId())) {
            throw new UnauthorizedAccessException("Você não tem permissão para acessar esta conta");
        }
    }

    private String generateUniqueAccountNumber() {
        for (int attempt = 0; attempt < 10; attempt++) {
            int base = 10_000_000 + secureRandom.nextInt(90_000_000);
            int checkDigit = base % 10;
            String candidate = base + "-" + checkDigit;
            if (!accountRepository.existsByAccountNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Não foi possível gerar um número de conta único");
    }
}
