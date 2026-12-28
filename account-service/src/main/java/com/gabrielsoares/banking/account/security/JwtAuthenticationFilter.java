package com.gabrielsoares.banking.account.security;

import com.gabrielsoares.banking.common.security.JwtTokenProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final String internalApiKey;

    public JwtAuthenticationFilter(
            JwtTokenProvider jwtTokenProvider,
            @Value("${security.internal.api-key}") String internalApiKey
    ) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.internalApiKey = internalApiKey;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String internalHeader = request.getHeader("X-Internal-Key");
        if (internalHeader != null && internalHeader.equals(internalApiKey)) {
            var auth = new UsernamePasswordAuthenticationToken(
                    new AuthenticatedUser(UUID.fromString("00000000-0000-0000-0000-000000000000"),
                            UUID.fromString("00000000-0000-0000-0000-000000000000"),
                            "internal@banking.local",
                            "INTERNAL"),
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_INTERNAL"))
            );
            SecurityContextHolder.getContext().setAuthentication(auth);
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            if (jwtTokenProvider.isValid(token) && "ACCESS".equals(jwtTokenProvider.extractTokenType(token))) {
                String role = jwtTokenProvider.extractRole(token);
                AuthenticatedUser principal = new AuthenticatedUser(
                        jwtTokenProvider.extractUserId(token),
                        jwtTokenProvider.extractCustomerId(token),
                        jwtTokenProvider.extractEmail(token),
                        role
                );
                var auth = new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))
                );
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        filterChain.doFilter(request, response);
    }
}
