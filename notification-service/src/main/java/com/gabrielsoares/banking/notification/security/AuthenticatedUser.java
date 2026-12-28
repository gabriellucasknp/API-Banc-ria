package com.gabrielsoares.banking.notification.security;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        UUID customerId,
        String email,
        String role
) {
}
