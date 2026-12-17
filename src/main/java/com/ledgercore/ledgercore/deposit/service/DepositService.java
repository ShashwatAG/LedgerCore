package com.ledgercore.ledgercore.deposit.service;
import com.ledgercore.ledgercore.account.entity.Account;
import com.ledgercore.ledgercore.account.repository.AccountRepository;

import com.ledgercore.ledgercore.deposit.dto.DepositRequest;
import com.ledgercore.ledgercore.deposit.dto.DepositResponse;

import com.ledgercore.ledgercore.ledger.entity.LedgerTransaction;
import com.ledgercore.ledgercore.ledger.entity.LedgerEntry;

import com.ledgercore.ledgercore.ledger.repository.LedgerTransactionRepository;
import com.ledgercore.ledgercore.ledger.repository.LedgerEntryRepository;

import com.ledgercore.ledgercore.common.exception.AccountNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
@Service
public class DepositService {
    private final AccountRepository accountRepository;
    private final LedgerTransactionRepository transactionRepository;
    private final LedgerEntryRepository entryRepository;

    public DepositService(
            AccountRepository accountRepository,
            LedgerTransactionRepository transactionRepository,
            LedgerEntryRepository entryRepository) {

        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.entryRepository = entryRepository;
    }

    @Transactional
    public DepositResponse deposit(DepositRequest request) {

        // 1. Find the customer's account.
        Account customer = accountRepository
                .findById(request.accountId())
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Customer account not found: " + request.accountId()
                        )
                );

        // 2. Prevent deposits into the system account.
        if (customer.getOwnerId() == 0L) {
            throw new IllegalArgumentException(
                    "Deposits into the system account are not allowed"
            );
        }

        long amount = request.amountPaise();

        // 3. Find the system funding account
        // having the same currency.
        Account systemAccount = accountRepository
                .findByOwnerIdAndCurrency(
                        0L,
                        customer.getCurrency()
                )
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "System funding account not found"
                        )
                );

        // 4. Create a transaction record.
        LedgerTransaction transaction =
                transactionRepository.saveAndFlush(
                        new LedgerTransaction("DEPOSIT", "COMPLETED")
                );

        // 5. Increase the customer's wallet balance.
        customer.credit(amount);

        accountRepository.save(customer);

        // 6. Create debit and credit entries.
        LedgerEntry debitEntry = new LedgerEntry(
                transaction,
                systemAccount,
                "DEBIT",
                amount
        );

        LedgerEntry creditEntry = new LedgerEntry(
                transaction,
                customer,
                "CREDIT",
                amount
        );

        entryRepository.saveAll(
                List.of(debitEntry, creditEntry)
        );

        // 7. Return the deposit result.
        return new DepositResponse(
                transaction.getId(),
                customer.getId(),
                amount,
                customer.getCachedBalance(),
                "COMPLETED"
        );
    }
}
