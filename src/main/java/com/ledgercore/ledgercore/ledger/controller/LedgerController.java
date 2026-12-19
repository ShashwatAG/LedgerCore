package com.ledgercore.ledgercore.ledger.controller;

import com.ledgercore.ledgercore.ledger.dto.TransactionHistoryResponse;
import com.ledgercore.ledgercore.ledger.service.LedgerService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long accountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Long userId = Long.parseLong(jwt.getSubject());

        return ResponseEntity.ok(
                ledgerService.getAccountTransactions(
                        userId,
                        accountId,
                        page,
                        size
                )
        );
    }
}