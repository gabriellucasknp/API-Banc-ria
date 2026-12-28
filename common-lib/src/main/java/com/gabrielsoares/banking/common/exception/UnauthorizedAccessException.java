package com.gabrielsoares.banking.common.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedAccessException extends BankingException {
    public UnauthorizedAccessException(String message) {
        super(message, HttpStatus.FORBIDDEN, "UNAUTHORIZED_ACCESS");
    }
}
