package com.ledgercore.ledgercore.ledger.repository;
import com.ledgercore.ledgercore.ledger.entity.LedgerTransaction;

import org.springframework.data.jpa.repository.JpaRepository;
public interface LedgerTransactionRepository  extends JpaRepository<LedgerTransaction, Long>{
}
