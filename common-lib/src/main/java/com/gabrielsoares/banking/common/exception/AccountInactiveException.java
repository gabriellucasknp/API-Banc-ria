package com.gabrielsoares.banking.common.exception;

import org.springframework.http.HttpStatus;

public class AccountInactiveException extends BankingException {
    public AccountInactiveException(String message) {
        super(message, HttpStatus.UNPROCESSABLE_ENTITY, "ACCOUNT_INACTIVE");
    }
}
