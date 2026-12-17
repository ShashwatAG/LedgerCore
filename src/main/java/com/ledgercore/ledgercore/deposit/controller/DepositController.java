
package com.ledgercore.ledgercore.deposit.controller;

import com.ledgercore.ledgercore.deposit.dto.DepositRequest;
import com.ledgercore.ledgercore.deposit.dto.DepositResponse;
import com.ledgercore.ledgercore.deposit.service.DepositService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/deposits")
public class DepositController {

    private final DepositService depositService;

    public DepositController(DepositService depositService) {
        this.depositService = depositService;
    }

    @PostMapping
    public ResponseEntity<DepositResponse> deposit(
            @Valid @RequestBody DepositRequest request) {

        DepositResponse response =
                depositService.deposit(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
