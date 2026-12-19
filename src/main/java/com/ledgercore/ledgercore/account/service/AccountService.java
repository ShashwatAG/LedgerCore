package com.ledgercore.ledgercore.account.service;

import com.ledgercore.ledgercore.account.entity.Account;
import com.ledgercore.ledgercore.account.repository.AccountRepository;
import com.ledgercore.ledgercore.account.dto.*;

import com.ledgercore.ledgercore.common.exception.AccountNotFoundException;
import com.ledgercore.ledgercore.common.exception.AccountAlreadyExistsException;

import com.ledgercore.ledgercore.user.entity.User;
import com.ledgercore.ledgercore.user.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class AccountService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;

    public AccountService(
            AccountRepository accountRepository,
            UserRepository userRepository) {

        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
    }

    // Create an account for the authenticated user.
    @Transactional
    public AccountResponse createAccount(
            Long userId,
            CreateAccountRequest request) {

        User user = userRepository.findById(userId)
                .filter(User::isEnabled)
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Authenticated user not found"
                        )
                );

        String currency = request.currency()
                .toUpperCase(Locale.ROOT);

        if (accountRepository.existsByUser_IdAndCurrency(
                userId, currency)) {

            throw new AccountAlreadyExistsException(
                    "Account already exists for this user and currency"
            );
        }

        Account account = new Account(user, currency);

        Account savedAccount =
                accountRepository.saveAndFlush(account);

        return mapToResponse(savedAccount);
    }

    // Retrieve an account only if the user owns it.
    public AccountResponse getAccount(
            Long userId,
            Long accountId) {

        Account account = accountRepository
                .findByIdAndUser_Id(accountId, userId)
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Account not found"
                        )
                );

        return mapToResponse(account);
    }

    // Retrieve balance only if the user owns the account.
    public BalanceResponse getBalance(
            Long userId,
            Long accountId) {

        Account account = accountRepository
                .findByIdAndUser_Id(accountId, userId)
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Account not found"
                        )
                );

        return new BalanceResponse(
                account.getId(),
                account.getCurrency(),
                account.getCachedBalance()
        );
    }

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