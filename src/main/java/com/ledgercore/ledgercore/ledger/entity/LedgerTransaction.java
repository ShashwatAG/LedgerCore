package com.ledgercore.ledgercore.ledger.entity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "transactions")
public class LedgerTransaction {
    public LedgerTransaction(
            String type,
            String status,
            String idempotencyKey,
            String requestHash) {

        this.type = type;
        this.status = status;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
    }
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "idempotency_key", unique = true)
    private String idempotencyKey;

    @Column(nullable = false, length = 30)
    private String type;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "request_hash", length = 64)
    private String requestHash;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    protected LedgerTransaction() {
    }

    public LedgerTransaction(String type, String status) {
        this.type = type;
        this.status = status;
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

    public String getType() {
        return type;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
