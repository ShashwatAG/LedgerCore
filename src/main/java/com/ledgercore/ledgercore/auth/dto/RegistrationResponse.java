package com.ledgercore.ledgercore.auth.dto;

import java.time.Instant;

public record RegistrationResponse(
        Long userId,
        String email,
        Instant createdAt
) {
}