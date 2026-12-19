package com.ledgercore.ledgercore.auth.service;

import com.ledgercore.ledgercore.auth.dto.RegisterRequest;
import com.ledgercore.ledgercore.auth.dto.RegistrationResponse;
import com.ledgercore.ledgercore.auth.dto.LoginRequest;
import com.ledgercore.ledgercore.auth.dto.TokenResponse;

import com.ledgercore.ledgercore.common.exception.EmailAlreadyExistsException;
import com.ledgercore.ledgercore.common.exception.InvalidCredentialsException;

import com.ledgercore.ledgercore.security.JwtService;

import com.ledgercore.ledgercore.user.entity.User;
import com.ledgercore.ledgercore.user.repository.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // Register a new user.
    @Transactional
    public RegistrationResponse register(RegisterRequest request) {

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        validatePasswordLength(request.password());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyExistsException(
                    "An account with this email already exists"
            );
        }

        String passwordHash =
                passwordEncoder.encode(request.password());

        User user = new User(email, passwordHash);

        User savedUser =
                userRepository.saveAndFlush(user);

        return new RegistrationResponse(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getCreatedAt()
        );
    }

    // Authenticate an existing user and generate a JWT.
    public TokenResponse login(LoginRequest request) {

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (request.password()
                .getBytes(StandardCharsets.UTF_8).length
                > MAX_PASSWORD_BYTES) {

            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Invalid email or password"
                        )
                );

        if (!user.isEnabled()
                || !passwordEncoder.matches(
                request.password(),
                user.getPasswordHash())) {

            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        return jwtService.generateAccessToken(user);
    }

    private void validatePasswordLength(String password) {

        int passwordBytes = password
                .getBytes(StandardCharsets.UTF_8)
                .length;

        if (passwordBytes > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException(
                    "Password must not exceed 72 UTF-8 bytes"
            );
        }
    }
}