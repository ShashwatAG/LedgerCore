package com.ledgercore.ledgercore.deposit.dto;

public record DepositResponse(
        Long transactionId,
        Long accountId,
        long amountPaise,
        long newBalancePaise,
        String status
) {}
