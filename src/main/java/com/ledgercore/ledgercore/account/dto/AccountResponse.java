package com.ledgercore.ledgercore.account.dto;
import java.time.Instant;
public record AccountResponse(
        Long id,
        Long ownerId,
        String currency,
        long balancePaise,
        Instant createdAt
) {}
