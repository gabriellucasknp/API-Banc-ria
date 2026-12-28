package com.gabrielsoares.banking.common.security;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private static final String SECRET = "super-secret-banking-key-with-more-than-32-bytes-length";

    @Test
    void shouldGenerateAndParseAccessToken() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 3600000, 86400000);
        UUID userId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();

        String token = provider.generateAccessToken(userId, customerId, "gabriel@bank.com", "CUSTOMER");

        assertThat(provider.isValid(token)).isTrue();
        assertThat(provider.extractUserId(token)).isEqualTo(userId);
        assertThat(provider.extractCustomerId(token)).isEqualTo(customerId);
        assertThat(provider.extractEmail(token)).isEqualTo("gabriel@bank.com");
        assertThat(provider.extractRole(token)).isEqualTo("CUSTOMER");
        assertThat(provider.extractTokenType(token)).isEqualTo("ACCESS");
    }

    @Test
    void shouldRejectTamperedToken() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 3600000, 86400000);
        assertThat(provider.isValid("invalid.jwt.token")).isFalse();
    }
}
