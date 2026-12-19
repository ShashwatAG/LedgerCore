package com.ledgercore.ledgercore.ledger.repository;

import com.ledgercore.ledgercore.ledger.entity.LedgerEntry;
import com.ledgercore.ledgercore.ledger.dto.TransactionHistoryItem;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LedgerEntryRepository
        extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry> findByTransactionId(Long transactionId);

    List<LedgerEntry> findByAccountId(Long accountId);

    @Query(
            value = """
            SELECT new com.ledgercore.ledgercore.ledger.dto.TransactionHistoryItem(
                tx.id,
                tx.type,
                tx.status,
                entry.direction,
                entry.amount,
                entry.createdAt
            )
            FROM LedgerEntry entry
            JOIN entry.transaction tx
            WHERE entry.account.id = :accountId
            ORDER BY entry.createdAt DESC, entry.id DESC
            """,
            countQuery = """
            SELECT COUNT(entry)
            FROM LedgerEntry entry
            WHERE entry.account.id = :accountId
            """
    )
    Page<TransactionHistoryItem> findHistoryByAccountId(
            @Param("accountId") Long accountId,
            Pageable pageable
    );
}