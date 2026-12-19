package com.ledgercore.ledgercore.transfer.dto;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
public record TransferRequest(
        @NotNull(message = "Sender account ID is required")
        @Positive(message = "Sender account ID must be positive")
        Long fromAccountId,

        @NotNull(message = "Receiver account ID is required")
        @Positive(message = "Receiver account ID must be positive")
        Long toAccountId,

        @NotNull(message = "Transfer amount is required")
        @Positive(message = "Transfer amount must be positive")
        Long amountPaise
) {}
