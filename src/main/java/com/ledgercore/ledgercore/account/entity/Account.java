package com.ledgercore.ledgercore.account.entity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "accounts",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_account_owner_currency",
                        columnNames = {"owner_id", "currency"}
                )
        }
)
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "cached_balance", nullable = false)
    private long cachedBalance = 0;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    // No-argument constructor.
    protected Account() {
    }

    // Constructor for creating customer accounts.
    public Account(Long ownerId, String currency) {
        this.ownerId = ownerId;
        this.currency = currency;
        this.cachedBalance = 0;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    // Getters

    public Long getId() {
        return id;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public String getCurrency() {
        return currency;
    }

    public long getCachedBalance() {
        return cachedBalance;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }


    public void credit(long amountPaise) {

        if (amountPaise <= 0) {
            throw new IllegalArgumentException(
                    "Credit amount must be positive"
            );
        }
        this.cachedBalance = Math.addExact(
                this.cachedBalance,
                amountPaise
        );
    }

    public void debit(long amountPaise) {
        if (amountPaise <= 0) {
            throw new IllegalArgumentException(
                    "Debit amount must be positive"
            );
        }
        if (this.cachedBalance < amountPaise) {
            throw new IllegalArgumentException(
                    "Insufficient account balance"
            );
        }
        this.cachedBalance = Math.subtractExact(
                this.cachedBalance,
                amountPaise
        );
    }

}