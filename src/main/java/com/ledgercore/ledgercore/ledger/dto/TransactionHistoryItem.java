package com.ledgercore.ledgercore.ledger.dto;



import java.time.Instant;

public record TransactionHistoryItem(
        Long transactionId,
        String type,
        String status,
        String direction,
        long amountPaise,
        Instant createdAt
) {
}