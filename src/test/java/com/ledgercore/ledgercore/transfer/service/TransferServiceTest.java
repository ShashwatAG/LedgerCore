
package com.ledgercore.ledgercore.transfer.service;
import com.ledgercore.ledgercore.common.exception.IdempotencyKeyConflictException;
import com.ledgercore.ledgercore.account.entity.Account;
import com.ledgercore.ledgercore.account.repository.AccountRepository;
import com.ledgercore.ledgercore.common.exception.AccountNotFoundException;
import com.ledgercore.ledgercore.common.exception.InsufficientFundsException;
import com.ledgercore.ledgercore.ledger.entity.LedgerEntry;
import com.ledgercore.ledgercore.ledger.entity.LedgerTransaction;
import com.ledgercore.ledgercore.ledger.repository.LedgerEntryRepository;
import com.ledgercore.ledgercore.ledger.repository.LedgerTransactionRepository;
import com.ledgercore.ledgercore.transfer.dto.TransferRequest;
import com.ledgercore.ledgercore.transfer.dto.TransferResponse;
import com.ledgercore.ledgercore.transfer.entity.IdempotencyRecord;
import com.ledgercore.ledgercore.transfer.repository.IdempotencyRecordRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TransferServiceTest {

    private AccountRepository accountRepository;
    private LedgerTransactionRepository transactionRepository;
    private LedgerEntryRepository entryRepository;
    private IdempotencyRecordRepository idempotencyRepository;

    private TransferService transferService;

    @BeforeEach
    void setUp() {

        accountRepository = mock(AccountRepository.class);
        transactionRepository = mock(LedgerTransactionRepository.class);
        entryRepository = mock(LedgerEntryRepository.class);
        idempotencyRepository = mock(IdempotencyRecordRepository.class);

        transferService = new TransferService(
                accountRepository,
                transactionRepository,
                entryRepository,
                idempotencyRepository
        );
    }

    // Helper method to assign generated account IDs.
    private void setAccountId(Account account, Long id) {
        try {
            var field = Account.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(account, id);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }

    // Helper method to simulate a generated transaction ID.
    private void setTransactionId(
            LedgerTransaction transaction,
            Long id
    ) {
        try {
            var field = LedgerTransaction.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(transaction, id);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }

    @Test
    void shouldRejectNullIdempotencyKey() {

        TransferRequest request =
                new TransferRequest(1L, 2L, 5000L);

        assertThrows(
                IllegalArgumentException.class,
                () -> transferService.transfer(null, request)
        );

        verifyNoInteractions(
                accountRepository,
                transactionRepository,
                entryRepository,
                idempotencyRepository
        );
    }

    @Test
    void shouldRejectBlankIdempotencyKey() {

        TransferRequest request =
                new TransferRequest(1L, 2L, 5000L);

        assertThrows(
                IllegalArgumentException.class,
                () -> transferService.transfer("   ", request)
        );

        verifyNoInteractions(
                accountRepository,
                transactionRepository,
                entryRepository,
                idempotencyRepository
        );
    }

    @Test
    void shouldRejectIdempotencyKeyLongerThan255Characters() {

        TransferRequest request =
                new TransferRequest(1L, 2L, 5000L);

        String longKey = "a".repeat(256);

        assertThrows(
                IllegalArgumentException.class,
                () -> transferService.transfer(longKey, request)
        );

        verifyNoInteractions(
                accountRepository,
                transactionRepository,
                entryRepository,
                idempotencyRepository
        );
    }

    @Test
    void shouldRejectTransferBetweenSameAccount() {

        TransferRequest request =
                new TransferRequest(1L, 1L, 5000L);

        assertThrows(
                IllegalArgumentException.class,
                () -> transferService.transfer("test-key-001", request)
        );

        verifyNoInteractions(
                accountRepository,
                transactionRepository,
                entryRepository,
                idempotencyRepository
        );
    }

    @Test
    void shouldSuccessfullyTransferMoney() {

        // Arrange: create accounts.
        Account sender = new Account(101L, "INR");
        Account receiver = new Account(202L, "INR");

        sender.credit(100000);

        setAccountId(sender, 1L);
        setAccountId(receiver, 2L);

        TransferRequest request =
                new TransferRequest(1L, 2L, 30000L);

        String key = "successful-transfer-001";

        // Create a real idempotency record.
        IdempotencyRecord record =
                IdempotencyRecord.createForTest(
                        "276e715295bac61b9d44d276ea92b48fc2a9b8a478d099a6fcaafe5a096b1857"
                );

        record.complete(
                100L,
                1L,
                2L,
                30000L,
                70000L,
                30000L
        );

        // Simulate successful idempotency-key reservation.
        when(idempotencyRepository.insertIfAbsent(
                eq(key), anyString()
        )).thenReturn(1);

        when(idempotencyRepository.findById(key))
                .thenReturn(Optional.of(record));

        // Simulate account locking.
        when(accountRepository.findAllByIdsForUpdate(anyList()))
                .thenReturn(List.of(sender, receiver));

        // Simulate saving the transaction.
        when(transactionRepository.saveAndFlush(
                any(LedgerTransaction.class)
        )).thenAnswer(invocation -> {

            LedgerTransaction transaction = invocation.getArgument(0);

            setTransactionId(transaction, 100L);

            return transaction;
        });

        // Act.
        TransferResponse response =
                transferService.transfer(key, request);

        // Assert: account balances.
        assertEquals(70000, sender.getCachedBalance());
        assertEquals(30000, receiver.getCachedBalance());

        // Assert: response.
        assertEquals(100L, response.transactionId());
        assertEquals(1L, response.fromAccountId());
        assertEquals(2L, response.toAccountId());
        assertEquals(30000L, response.amountPaise());
        assertEquals(70000L, response.senderBalancePaise());
        assertEquals(30000L, response.receiverBalancePaise());
        assertEquals("COMPLETED", response.status());

        // Assert: ledger entries.
        ArgumentCaptor<List<LedgerEntry>> captor =
                ArgumentCaptor.forClass(List.class);

        verify(entryRepository).saveAll(captor.capture());

        List<LedgerEntry> entries = captor.getValue();

        assertEquals(2, entries.size());

        assertEquals("DEBIT", entries.get(0).getDirection());
        assertEquals("CREDIT", entries.get(1).getDirection());

        assertEquals(30000, entries.get(0).getAmount());
        assertEquals(30000, entries.get(1).getAmount());

        // Assert: idempotency record.
        assertEquals("COMPLETED", record.getStatus());
        assertEquals(100L, record.getTransactionId());

        verify(idempotencyRepository).save(record);
    }
    @Test
    void shouldRejectTransferWhenSenderHasInsufficientFunds() {

        // Arrange
        Account sender = new Account(101L, "INR");
        Account receiver = new Account(202L, "INR");

        sender.credit(10000);

        setAccountId(sender, 1L);
        setAccountId(receiver, 2L);

        TransferRequest request =
                new TransferRequest(1L, 2L, 20000L);

        String key = "insufficient-funds-001";

        when(idempotencyRepository.insertIfAbsent(
                eq(key), anyString()
        )).thenReturn(1);

        when(idempotencyRepository.findById(key))
                .thenReturn(Optional.of(
                        IdempotencyRecord.createForTest("ba8d2622c0de694d84804c42b39e4607467aa6bc4b312cf139bbe328a82314f5"
                        )
                ));

        when(accountRepository.findAllByIdsForUpdate(anyList()))
                .thenReturn(List.of(sender, receiver));

        // Act & Assert
        assertThrows(
                InsufficientFundsException.class,
                () -> transferService.transfer(key, request)
        );

        // Balances must remain unchanged.
        assertEquals(10000, sender.getCachedBalance());
        assertEquals(0, receiver.getCachedBalance());

        // No transaction or ledger entries should be created.
        verify(transactionRepository, never())
                .saveAndFlush(any(LedgerTransaction.class));

        verify(entryRepository, never())
                .saveAll(anyList());

        verify(idempotencyRepository, never())
                .save(any(IdempotencyRecord.class));
    }

    @Test
    void shouldRejectTransferWhenReceiverDoesNotExist() {

        // Arrange
        Account sender = new Account(101L, "INR");

        sender.credit(100000);
        setAccountId(sender, 1L);

        TransferRequest request =
                new TransferRequest(1L, 2L, 30000L);

        String key = "missing-receiver-001";

        when(idempotencyRepository.insertIfAbsent(
                eq(key), anyString()
        )).thenReturn(1);

        when(idempotencyRepository.findById(key))
                .thenReturn(Optional.of(
                        IdempotencyRecord.createForTest(
                                "276e715295bac61b9d44d276ea92b48fc2a9b8a478d099a6fcaafe5a096b1857"
                        )
                ));

        // Only the sender account exists.
        when(accountRepository.findAllByIdsForUpdate(anyList()))
                .thenReturn(List.of(sender));

        // Act & Assert
        assertThrows(
                AccountNotFoundException.class,
                () -> transferService.transfer(key, request)
        );

        assertEquals(100000, sender.getCachedBalance());

        verify(transactionRepository, never())
                .saveAndFlush(any(LedgerTransaction.class));

        verify(entryRepository, never())
                .saveAll(anyList());

        verify(idempotencyRepository, never())
                .save(any(IdempotencyRecord.class));
    }
    @Test
    void shouldReturnOriginalResponseForDuplicateRequest() {

        String key = "duplicate-transfer-001";

        TransferRequest request =
                new TransferRequest(1L, 2L, 30000L);

        IdempotencyRecord record =
                IdempotencyRecord.createForTest(
                        "276e715295bac61b9d44d276ea92b48fc2a9b8a478d099a6fcaafe5a096b1857"
                );

        record.complete(
                100L,
                1L,
                2L,
                30000L,
                70000L,
                30000L
        );

        when(idempotencyRepository.insertIfAbsent(
                eq(key), anyString()
        )).thenReturn(0);

        when(idempotencyRepository.findById(key))
                .thenReturn(Optional.of(record));

        TransferResponse response =
                transferService.transfer(key, request);

        assertEquals(100L, response.transactionId());
        assertEquals(70000L, response.senderBalancePaise());
        assertEquals(30000L, response.receiverBalancePaise());
        assertEquals("COMPLETED", response.status());

        verifyNoInteractions(
                accountRepository,
                transactionRepository,
                entryRepository
        );

        verify(idempotencyRepository, never())
                .save(any(IdempotencyRecord.class));
    }

    @Test
    void shouldRejectSameKeyWithDifferentRequest() {

        String key = "duplicate-transfer-002";

        TransferRequest originalRequest =
                new TransferRequest(1L, 2L, 30000L);

        TransferRequest differentRequest =
                new TransferRequest(1L, 2L, 50000L);

        IdempotencyRecord record =
                IdempotencyRecord.createForTest(
                        "276e715295bac61b9d44d276ea92b48fc2a9b8a478d099a6fcaafe5a096b1857"
                );

        when(idempotencyRepository.insertIfAbsent(
                eq(key), anyString()
        )).thenReturn(0);

        when(idempotencyRepository.findById(key))
                .thenReturn(Optional.of(record));

        assertThrows(
                IdempotencyKeyConflictException.class,
                () -> transferService.transfer(key, differentRequest)
        );

        verifyNoInteractions(
                accountRepository,
                transactionRepository,
                entryRepository
        );
    }
}
