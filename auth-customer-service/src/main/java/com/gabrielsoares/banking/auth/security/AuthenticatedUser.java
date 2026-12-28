package com.gabrielsoares.banking.auth.security;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        UUID customerId,
        String email,
        String role
) {
}
