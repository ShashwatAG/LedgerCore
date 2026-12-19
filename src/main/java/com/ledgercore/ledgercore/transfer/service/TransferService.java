
package com.ledgercore.ledgercore.transfer.service;

import com.ledgercore.ledgercore.account.entity.Account;
import com.ledgercore.ledgercore.account.repository.AccountRepository;

import com.ledgercore.ledgercore.common.exception.AccountNotFoundException;
import com.ledgercore.ledgercore.common.exception.InsufficientFundsException;
import com.ledgercore.ledgercore.common.exception.IdempotencyKeyConflictException;
import com.ledgercore.ledgercore.common.exception.IdempotencyInProgressException;

import com.ledgercore.ledgercore.ledger.entity.LedgerTransaction;
import com.ledgercore.ledgercore.ledger.entity.LedgerEntry;
import com.ledgercore.ledgercore.ledger.repository.LedgerTransactionRepository;
import com.ledgercore.ledgercore.ledger.repository.LedgerEntryRepository;

import com.ledgercore.ledgercore.transfer.dto.TransferRequest;
import com.ledgercore.ledgercore.transfer.dto.TransferResponse;
import com.ledgercore.ledgercore.transfer.entity.IdempotencyRecord;
import com.ledgercore.ledgercore.transfer.repository.IdempotencyRecordRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final LedgerTransactionRepository transactionRepository;
    private final LedgerEntryRepository entryRepository;
    private final IdempotencyRecordRepository idempotencyRepository;

    public TransferService(
            AccountRepository accountRepository,
            LedgerTransactionRepository transactionRepository,
            LedgerEntryRepository entryRepository,
            IdempotencyRecordRepository idempotencyRepository) {

        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.entryRepository = entryRepository;
        this.idempotencyRepository = idempotencyRepository;
    }

    @Transactional
    public TransferResponse transfer(
            String idempotencyKey,
            TransferRequest request) {

        // 1. Validate the idempotency key.
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 255) {

            throw new IllegalArgumentException(
                    "A valid Idempotency-Key header is required"
            );
        }

        // 2. Prevent transfers to the same account.
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new IllegalArgumentException(
                    "Sender and receiver accounts must be different"
            );
        }

        // 3. Calculate a hash of the request.
        String requestHash = calculateRequestHash(request);

        // 4. Atomically reserve the idempotency key.
        int inserted = idempotencyRepository.insertIfAbsent(
                idempotencyKey,
                requestHash
        );

        IdempotencyRecord idempotencyRecord =
                idempotencyRepository.findById(idempotencyKey)
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "Could not retrieve idempotency record"
                                )
                        );

        // 5. Handle an already-used idempotency key.
        if (inserted == 0) {

            if (!idempotencyRecord.getRequestHash()
                    .equals(requestHash)) {

                throw new IdempotencyKeyConflictException(
                        "This Idempotency-Key was already used " +
                                "with different transfer details"
                );
            }

            if ("COMPLETED".equals(idempotencyRecord.getStatus())) {
                return toResponse(idempotencyRecord);
            }

            throw new IdempotencyInProgressException(
                    "This transfer request is already being processed"
            );
        }

        // 6. Lock both accounts in ascending ID order.
        List<Account> lockedAccounts =
                accountRepository.findAllByIdsForUpdate(
                        List.of(
                                request.fromAccountId(),
                                request.toAccountId()
                        )
                );

        Map<Long, Account> accounts =
                lockedAccounts.stream().collect(
                        Collectors.toMap(
                                Account::getId,
                                Function.identity()
                        )
                );

        Account sender = accounts.get(request.fromAccountId());

        Account receiver = accounts.get(request.toAccountId());

        if (sender == null) {
            throw new AccountNotFoundException(
                    "Sender account not found"
            );
        }

        if (receiver == null) {
            throw new AccountNotFoundException(
                    "Receiver account not found"
            );
        }

        // 7. System accounts cannot participate in customer transfers.
        if (sender.getOwnerId() == 0L
                || receiver.getOwnerId() == 0L) {

            throw new IllegalArgumentException(
                    "Transfers involving system accounts are not allowed"
            );
        }

        // 8. Both accounts must use the same currency.
        if (!sender.getCurrency().equals(receiver.getCurrency())) {
            throw new IllegalArgumentException(
                    "Currency mismatch between accounts"
            );
        }

        long amount = request.amountPaise();

        // 9. Check available balance.
        if (sender.getCachedBalance() < amount) {
            throw new InsufficientFundsException(
                    "Insufficient balance in sender account"
            );
        }

        // 10. Update both account balances.
        sender.debit(amount);
        receiver.credit(amount);

        // Both Account objects are managed by JPA.
        // Hibernate detects their changes and updates them
        // when the transaction commits.

        // 11. Create the transaction record.
        LedgerTransaction transaction =
                transactionRepository.saveAndFlush(
                        new LedgerTransaction(
                                "TRANSFER",
                                "COMPLETED",
                                idempotencyKey,
                                requestHash
                        )
                );

        // 12. Create debit and credit ledger entries.
        LedgerEntry debitEntry = new LedgerEntry(
                transaction,
                sender,
                "DEBIT",
                amount
        );

        LedgerEntry creditEntry = new LedgerEntry(
                transaction,
                receiver,
                "CREDIT",
                amount
        );

        entryRepository.saveAll(
                List.of(debitEntry, creditEntry)
        );

        // 13. Store the original response for idempotent retries.
        idempotencyRecord.complete(
                transaction.getId(),
                sender.getId(),
                receiver.getId(),
                amount,
                sender.getCachedBalance(),
                receiver.getCachedBalance()
        );

        idempotencyRepository.save(idempotencyRecord);

        // 14. Return the response.
        return toResponse(idempotencyRecord);
    }

    private String calculateRequestHash(TransferRequest request) {

        String data =
                request.fromAccountId() + "|" +
                        request.toAccountId() + "|" +
                        request.amountPaise();

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    data.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable",
                    ex
            );
        }
    }

    private TransferResponse toResponse(
            IdempotencyRecord record) {

        return new TransferResponse(
                record.getTransactionId(),
                record.getFromAccountId(),
                record.getToAccountId(),
                record.getAmountPaise(),
                record.getSenderBalanceAfter(),
                record.getReceiverBalanceAfter(),
                record.getStatus()
        );
    }
}
