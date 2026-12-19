package com.ledgercore.ledgercore.transfer.dto;

public record TransferResponse(
        Long transactionId,

        Long fromAccountId,

        Long toAccountId,

        long amountPaise,

        long senderBalancePaise,

        long receiverBalancePaise,

        String status
) {}
