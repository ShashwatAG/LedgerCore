package com.ledgercore.ledgercore.account.repository;

import com.ledgercore.ledgercore.account.entity.Account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.Collection;
import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository
        extends JpaRepository<Account, Long> {

    // Legacy account lookups.
    Optional<Account> findByOwnerIdAndCurrency(
            Long ownerId,
            String currency
    );

    boolean existsByOwnerIdAndCurrency(
            Long ownerId,
            String currency
    );

    // Authenticated user account lookups.
    Optional<Account> findByIdAndUser_Id(
            Long accountId,
            Long userId
    );

    boolean existsByIdAndUser_Id(
            Long accountId,
            Long userId
    );

    Optional<Account> findByUser_IdAndCurrency(
            Long userId,
            String currency
    );

    boolean existsByUser_IdAndCurrency(
            Long userId,
            String currency
    );

    // Lock accounts in ascending ID order during transfers.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM Account a
            WHERE a.id IN :accountIds
            ORDER BY a.id
            """)
    List<Account> findAllByIdsForUpdate(
            @Param("accountIds") Collection<Long> accountIds
    );
}