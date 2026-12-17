package com.ledgercore.ledgercore.deposit.dto;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
public record DepositRequest(
        @NotNull(message = "Account ID is required")
        @Positive(message = "Account ID must be positive")
        Long accountId,

        @NotNull(message = "Deposit amount is required")
        @Positive(message = "Deposit amount must be positive")
        Long amountPaise
) {}
