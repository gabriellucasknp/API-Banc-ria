package com.gabrielsoares.banking.transaction.security;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        UUID customerId,
        String email,
        String role
) {
    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
}
