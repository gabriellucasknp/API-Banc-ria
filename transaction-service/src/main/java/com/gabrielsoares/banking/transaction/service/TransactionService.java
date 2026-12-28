package com.gabrielsoares.banking.transaction.service;

import com.gabrielsoares.banking.common.event.TransactionEvent;
import com.gabrielsoares.banking.common.exception.InvalidOperationException;
import com.gabrielsoares.banking.common.exception.ResourceNotFoundException;
import com.gabrielsoares.banking.common.exception.UnauthorizedAccessException;
import com.gabrielsoares.banking.transaction.client.AccountServiceClient;
import com.gabrielsoares.banking.transaction.client.AccountSummary;
import com.gabrielsoares.banking.transaction.domain.entity.Transaction;
import com.gabrielsoares.banking.transaction.domain.enums.TransactionType;
import com.gabrielsoares.banking.transaction.dto.DepositWithdrawalRequest;
import com.gabrielsoares.banking.transaction.dto.TransactionResponse;
import com.gabrielsoares.banking.transaction.dto.TransferRequest;
import com.gabrielsoares.banking.transaction.messaging.TransactionEventPublisher;
import com.gabrielsoares.banking.transaction.repository.TransactionRepository;
import com.gabrielsoares.banking.transaction.security.AuthenticatedUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountServiceClient accountServiceClient;
    private final TransactionEventPublisher eventPublisher;

    public TransactionService(
            TransactionRepository transactionRepository,
            AccountServiceClient accountServiceClient,
            TransactionEventPublisher eventPublisher
    ) {
        this.transactionRepository = transactionRepository;
        this.accountServiceClient = accountServiceClient;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public TransactionResponse deposit(DepositWithdrawalRequest request, String idempotencyKey, AuthenticatedUser user) {
        Optional<Transaction> existing = findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return TransactionResponse.from(existing.get());
        }

        AccountSummary account = accountServiceClient.getAccount(request.accountId());
        verifyOwnership(account, user);

        accountServiceClient.credit(request.accountId(), request.amount());

        Transaction tx = transactionRepository.save(new Transaction(
                normalizeKey(idempotencyKey),
                request.accountId(),
                null,
                account.customerId(),
                TransactionType.DEPOSIT,
                request.amount(),
                request.description() != null ? request.description() : "Depósito em conta"
        ));

        eventPublisher.publish(new TransactionEvent(
                tx.getId(), tx.getCustomerId(), tx.getAccountId(), null,
                tx.getType().name(), tx.getAmount(), tx.getDescription(), tx.getCreatedAt()
        ));

        return TransactionResponse.from(tx);
    }

    @Transactional
    public TransactionResponse withdraw(DepositWithdrawalRequest request, String idempotencyKey, AuthenticatedUser user) {
        Optional<Transaction> existing = findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return TransactionResponse.from(existing.get());
        }

        AccountSummary account = accountServiceClient.getAccount(request.accountId());
        verifyOwnership(account, user);

        accountServiceClient.debit(request.accountId(), request.amount());

        Transaction tx = transactionRepository.save(new Transaction(
                normalizeKey(idempotencyKey),
                request.accountId(),
                null,
                account.customerId(),
                TransactionType.WITHDRAWAL,
                request.amount(),
                request.description() != null ? request.description() : "Saque em conta"
        ));

        eventPublisher.publish(new TransactionEvent(
                tx.getId(), tx.getCustomerId(), tx.getAccountId(), null,
                tx.getType().name(), tx.getAmount(), tx.getDescription(), tx.getCreatedAt()
        ));

        return TransactionResponse.from(tx);
    }

    @Transactional
    public TransactionResponse transfer(TransferRequest request, String idempotencyKey, AuthenticatedUser user) {
        if (request.sourceAccountId().equals(request.destinationAccountId())) {
            throw new InvalidOperationException("Conta de origem e destino não podem ser iguais");
        }

        Optional<Transaction> existing = findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return TransactionResponse.from(existing.get());
        }

        AccountSummary sourceAccount = accountServiceClient.getAccount(request.sourceAccountId());
        verifyOwnership(sourceAccount, user);
        AccountSummary destinationAccount = accountServiceClient.getAccount(request.destinationAccountId());

        accountServiceClient.transfer(request.sourceAccountId(), request.destinationAccountId(), request.amount());

        String desc = request.description() != null ? request.description() : "Transferência bancária";

        Transaction outTx = transactionRepository.save(new Transaction(
                normalizeKey(idempotencyKey),
                request.sourceAccountId(),
                request.destinationAccountId(),
                sourceAccount.customerId(),
                TransactionType.TRANSFER_OUT,
                request.amount(),
                desc
        ));

        transactionRepository.save(new Transaction(
                null,
                request.destinationAccountId(),
                request.sourceAccountId(),
                destinationAccount.customerId(),
                TransactionType.TRANSFER_IN,
                request.amount(),
                desc
        ));

        eventPublisher.publish(new TransactionEvent(
                outTx.getId(), sourceAccount.customerId(), request.sourceAccountId(), request.destinationAccountId(),
                TransactionType.TRANSFER_OUT.name(), outTx.getAmount(), desc, outTx.getCreatedAt()
        ));

        return TransactionResponse.from(outTx);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> getStatement(
            UUID accountId,
            Instant fromDate,
            Instant toDate,
            Pageable pageable,
            AuthenticatedUser user
    ) {
        AccountSummary account = accountServiceClient.getAccount(accountId);
        verifyOwnership(account, user);
        return transactionRepository.findStatement(accountId, fromDate, toDate, pageable)
                .map(TransactionResponse::from);
    }

    @Transactional(readOnly = true)
    public TransactionResponse getById(UUID transactionId, AuthenticatedUser user) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transação não encontrada"));
        if (!user.isAdmin() && !tx.getCustomerId().equals(user.customerId())) {
            throw new UnauthorizedAccessException("Você não tem permissão para acessar esta transação");
        }
        return TransactionResponse.from(tx);
    }

    private Optional<Transaction> findByIdempotencyKey(String key) {
        String normalized = normalizeKey(key);
        if (normalized == null) {
            return Optional.empty();
        }
        return transactionRepository.findByIdempotencyKey(normalized);
    }

    private String normalizeKey(String key) {
        return (key == null || key.isBlank()) ? null : key.trim();
    }

    private void verifyOwnership(AccountSummary account, AuthenticatedUser user) {
        if (!user.isAdmin() && !account.customerId().equals(user.customerId())) {
            throw new UnauthorizedAccessException("Você não tem permissão para movimentar esta conta");
        }
    }
}
