package com.ledgercore.ledgercore.account.controller;

import com.ledgercore.ledgercore.account.service.AccountService;
import com.ledgercore.ledgercore.account.dto.*;

import jakarta.validation.Valid;

import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    // Create an account for the authenticated user.
    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateAccountRequest request) {

        Long userId = Long.parseLong(jwt.getSubject());

        AccountResponse response =
                accountService.createAccount(userId, request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Get account details.
    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getAccount(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {

        Long userId = Long.parseLong(jwt.getSubject());

        return ResponseEntity.ok(
                accountService.getAccount(userId, id)
        );
    }

    // Get account balance.
    @GetMapping("/{id}/balance")
    public ResponseEntity<BalanceResponse> getBalance(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {

        Long userId = Long.parseLong(jwt.getSubject());

        return ResponseEntity.ok(
                accountService.getBalance(userId, id)
        );
    }
}