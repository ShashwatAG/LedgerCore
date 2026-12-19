package com.ledgercore.ledgercore.account.repository;
import com.ledgercore.ledgercore.account.entity.Account;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
public interface AccountRepository extends JpaRepository<Account,Long>{
    Optional<Account> findByOwnerIdAndCurrency(
            Long ownerId,
            String currency
    );

    boolean existsByOwnerIdAndCurrency(
            Long ownerId,
            String currency
    );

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
