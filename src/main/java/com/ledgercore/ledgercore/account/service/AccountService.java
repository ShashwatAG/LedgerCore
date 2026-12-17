package com.ledgercore.ledgercore.account.service;
import com.ledgercore.ledgercore.account.entity.Account;
import com.ledgercore.ledgercore.account.repository.AccountRepository;
import com.ledgercore.ledgercore.account.dto.*;

import com.ledgercore.ledgercore.common.exception.AccountNotFoundException;
import com.ledgercore.ledgercore.common.exception.AccountAlreadyExistsException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
@Service
@Transactional(readOnly = true)
public class AccountService {
    private final AccountRepository accountRepository;

    // Constructor injection
    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    // Create a new account
    @Transactional
    public AccountResponse createAccount(
            CreateAccountRequest request) {

        String currency =
                request.currency().toUpperCase(Locale.ROOT);

        // Check whether this owner already has
        // an account in this currency.
        if (accountRepository.existsByOwnerIdAndCurrency(
                request.ownerId(), currency)) {

            throw new AccountAlreadyExistsException(
                    "Account already exists for this owner and currency"
            );
        }

        // Create the account
        Account account = new Account(
                request.ownerId(),
                currency
        );

        // Save it to PostgreSQL
        Account savedAccount =
                accountRepository.saveAndFlush(account);

        return mapToResponse(savedAccount);
    }

    // Retrieve an account
    public AccountResponse getAccount(Long accountId) {

        Account account = accountRepository
                .findById(accountId)
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Account not found: " + accountId
                        )
                );

        return mapToResponse(account);
    }

    // Retrieve account balance
    public BalanceResponse getBalance(Long accountId) {

        Account account = accountRepository
                .findById(accountId)
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Account not found: " + accountId
                        )
                );

        return new BalanceResponse(
                account.getId(),
                account.getCurrency(),
                account.getCachedBalance()
        );
    }

    // Convert Entity into DTO
    private AccountResponse mapToResponse(Account account) {

        return new AccountResponse(
                account.getId(),
                account.getOwnerId(),
                account.getCurrency(),
                account.getCachedBalance(),
                account.getCreatedAt()
        );
    }
}
