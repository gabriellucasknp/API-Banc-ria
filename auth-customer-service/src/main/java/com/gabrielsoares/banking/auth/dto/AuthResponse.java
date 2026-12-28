package com.gabrielsoares.banking.auth.dto;

import java.util.UUID;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UUID userId,
        UUID customerId,
        String email,
        String role
) {
}
