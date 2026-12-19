package com.ledgercore.ledgercore.ledger.dto;

import java.util.List;

public record TransactionHistoryResponse(
        List<TransactionHistoryItem> transactions,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}