package com.ledgercore.ledgercore.ledger.entity;
import com.ledgercore.ledgercore.account.entity.Account;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false)
    private LedgerTransaction transaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(nullable = false, length = 10)
    private String direction;

    @Column(nullable = false)
    private long amount;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    protected LedgerEntry() {
    }

    public LedgerEntry(
            LedgerTransaction transaction,
            Account account,
            String direction,
            long amount) {

        this.transaction = transaction;
        this.account = account;
        this.direction = direction;
        this.amount = amount;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public String getDirection() {
        return direction;
    }

    public long getAmount() {
        return amount;
    }
}
