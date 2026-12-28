package com.gabrielsoares.banking.account.controller;

import com.gabrielsoares.banking.account.dto.AccountResponse;
import com.gabrielsoares.banking.account.dto.BalanceAdjustmentRequest;
import com.gabrielsoares.banking.account.dto.InternalTransferRequest;
import com.gabrielsoares.banking.account.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/internal/accounts")
public class InternalAccountController {

    private final AccountService accountService;

    public InternalAccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(accountService.getByIdInternal(id));
    }

    @PostMapping("/{id}/credit")
    public ResponseEntity<AccountResponse> credit(
            @PathVariable UUID id,
            @Valid @RequestBody BalanceAdjustmentRequest request
    ) {
        return ResponseEntity.ok(accountService.credit(id, request.amount()));
    }

    @PostMapping("/{id}/debit")
    public ResponseEntity<AccountResponse> debit(
            @PathVariable UUID id,
            @Valid @RequestBody BalanceAdjustmentRequest request
    ) {
        return ResponseEntity.ok(accountService.debit(id, request.amount()));
    }

    @PostMapping("/transfer")
    public ResponseEntity<Void> transfer(@Valid @RequestBody InternalTransferRequest request) {
        accountService.transfer(request);
        return ResponseEntity.noContent().build();
    }
}
