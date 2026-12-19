package com.ledgercore.ledgercore.account.entity;

import com.ledgercore.ledgercore.user.entity.User;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "accounts",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_account_user_currency",
                        columnNames = {"user_id", "currency"}
                )
        }
)
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Retained for compatibility with existing accounts
    // and the system funding account.
    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    // Registered account owner.
    // Null for legacy accounts and the system account.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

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

    protected Account() {
    }

    // Legacy constructor retained for existing records and tests.
    public Account(Long ownerId, String currency) {
        this.ownerId = ownerId;
        this.currency = currency;
        this.cachedBalance = 0;
        this.user = null;
    }

    // Constructor for authenticated customer accounts.
    public Account(User user, String currency) {

        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException(
                    "A persisted user is required"
            );
        }

        this.user = user;
        this.ownerId = user.getId();
        this.currency = currency;
        this.cachedBalance = 0;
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

    public Long getOwnerId() {
        return ownerId;
    }

    public User getUser() {
        return user;
    }

    public Long getUserId() {
        return user == null ? null : user.getId();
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