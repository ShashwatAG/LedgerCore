package com.ledgercore.ledgercore.account.dto;

public record BalanceResponse(
        Long accountId,
        String currency,
        long balancePaise
) {}
