package com.ledgercore.ledgercore.account.repository;
import com.ledgercore.ledgercore.account.entity.Account;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account,Long>{
    Optional<Account> findByOwnerIdAndCurrency(
            Long ownerId,
            String currency
    );

    boolean existsByOwnerIdAndCurrency(
            Long ownerId,
            String currency
    );
}
