package com.ledgercore.ledgercore.ledger.service;

import com.ledgercore.ledgercore.account.repository.AccountRepository;
import com.ledgercore.ledgercore.common.exception.AccountNotFoundException;
import com.ledgercore.ledgercore.ledger.dto.TransactionHistoryItem;
import com.ledgercore.ledgercore.ledger.dto.TransactionHistoryResponse;
import com.ledgercore.ledgercore.ledger.repository.LedgerEntryRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LedgerService {

    private final AccountRepository accountRepository;
    private final LedgerEntryRepository entryRepository;

    public LedgerService(
            AccountRepository accountRepository,
            LedgerEntryRepository entryRepository) {

        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
    }

    public TransactionHistoryResponse getAccountTransactions(
            Long accountId,
            int page,
            int size) {

        // Validate pagination.
        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page index cannot be negative"
            );
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100"
            );
        }

        // Verify that the account exists.
        if (!accountRepository.existsById(accountId)) {
            throw new AccountNotFoundException(
                    "Account not found: " + accountId
            );
        }

        // Retrieve paginated transaction history.
        Page<TransactionHistoryItem> history =
                entryRepository.findHistoryByAccountId(
                        accountId,
                        PageRequest.of(page, size)
                );

        // Convert the result into our API response.
        return new TransactionHistoryResponse(
                history.getContent(),
                history.getNumber(),
                history.getSize(),
                history.getTotalElements(),
                history.getTotalPages(),
                history.isFirst(),
                history.isLast()
        );
    }
}