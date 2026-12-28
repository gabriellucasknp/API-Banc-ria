package com.gabrielsoares.banking.common.exception;

import org.springframework.http.HttpStatus;

public class DuplicateResourceException extends BankingException {
    public DuplicateResourceException(String message) {
        super(message, HttpStatus.CONFLICT, "DUPLICATE_RESOURCE");
    }
}
