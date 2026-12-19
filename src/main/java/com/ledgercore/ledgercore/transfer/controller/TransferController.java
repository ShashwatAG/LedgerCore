
package com.ledgercore.ledgercore.transfer.controller;

import com.ledgercore.ledgercore.transfer.dto.TransferRequest;
import com.ledgercore.ledgercore.transfer.dto.TransferResponse;
import com.ledgercore.ledgercore.transfer.service.TransferService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {

        TransferResponse response =
                transferService.transfer(idempotencyKey, request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
