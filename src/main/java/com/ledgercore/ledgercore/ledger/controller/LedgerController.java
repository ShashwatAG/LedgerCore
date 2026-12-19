package com.ledgercore.ledgercore.ledger.controller;

import com.ledgercore.ledgercore.ledger.dto.TransactionHistoryResponse;
import com.ledgercore.ledgercore.ledger.service.LedgerService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/accounts")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping("/{accountId}/transactions")
    public ResponseEntity<TransactionHistoryResponse> getAccountTransactions(
            @PathVariable Long accountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return ResponseEntity.ok(
                ledgerService.getAccountTransactions(
                        accountId,
                        page,
                        size
                )
        );
    }
}