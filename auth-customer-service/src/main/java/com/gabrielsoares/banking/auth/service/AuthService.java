package com.gabrielsoares.banking.auth.service;

import com.gabrielsoares.banking.auth.domain.entity.Customer;
import com.gabrielsoares.banking.auth.domain.entity.User;
import com.gabrielsoares.banking.auth.domain.enums.Role;
import com.gabrielsoares.banking.auth.dto.AuthResponse;
import com.gabrielsoares.banking.auth.dto.LoginRequest;
import com.gabrielsoares.banking.auth.dto.RefreshTokenRequest;
import com.gabrielsoares.banking.auth.dto.RegisterRequest;
import com.gabrielsoares.banking.auth.repository.CustomerRepository;
import com.gabrielsoares.banking.auth.repository.UserRepository;
import com.gabrielsoares.banking.common.exception.DuplicateResourceException;
import com.gabrielsoares.banking.common.exception.InvalidOperationException;
import com.gabrielsoares.banking.common.exception.UnauthorizedAccessException;
import com.gabrielsoares.banking.common.security.JwtTokenProvider;
import com.gabrielsoares.banking.common.validation.CpfValidator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
            UserRepository userRepository,
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider
    ) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedCpf = CpfValidator.normalize(request.cpf());
        if (!CpfValidator.isValid(normalizedCpf)) {
            throw new InvalidOperationException("CPF informado é inválido");
        }
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("Já existe um usuário cadastrado com este e-mail");
        }
        if (customerRepository.existsByCpf(normalizedCpf)) {
            throw new DuplicateResourceException("Já existe um cliente cadastrado com este CPF");
        }

        Customer customer = new Customer(
                request.fullName().trim(),
                normalizedCpf,
                request.phone(),
                request.birthDate()
        );
        User user = new User(
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                Role.CUSTOMER,
                customer
        );
        User saved = userRepository.save(user);
        return buildAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new UnauthorizedAccessException("Credenciais inválidas"));

        if (!user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedAccessException("Credenciais inválidas");
        }
        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(RefreshTokenRequest request) {
        String token = request.refreshToken();
        if (!jwtTokenProvider.isValid(token) || !"REFRESH".equals(jwtTokenProvider.extractTokenType(token))) {
            throw new UnauthorizedAccessException("Refresh token inválido ou expirado");
        }
        UUID userId = jwtTokenProvider.extractUserId(token);
        User user = userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new UnauthorizedAccessException("Usuário inativo ou inexistente"));

        return buildAuthResponse(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtTokenProvider.generateAccessToken(
                user.getId(), user.getCustomer().getId(), user.getEmail(), user.getRole().name()
        );
        String refreshToken = jwtTokenProvider.generateRefreshToken(
                user.getId(), user.getCustomer().getId(), user.getEmail(), user.getRole().name()
        );
        return new AuthResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtTokenProvider.getAccessTokenExpirationMs() / 1000,
                user.getId(),
                user.getCustomer().getId(),
                user.getEmail(),
                user.getRole().name()
        );
    }
}
