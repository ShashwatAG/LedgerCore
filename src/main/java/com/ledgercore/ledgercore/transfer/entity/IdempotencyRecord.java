package com.ledgercore.ledgercore.transfer.entity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "idempotency_records")
public class IdempotencyRecord {

    @Id
    @Column(name = "idempotency_key", length = 255)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "from_account_id")
    private Long fromAccountId;

    @Column(name = "to_account_id")
    private Long toAccountId;

    @Column(name = "amount_paise")
    private Long amountPaise;

    @Column(name = "sender_balance_after")
    private Long senderBalanceAfter;

    @Column(name = "receiver_balance_after")
    private Long receiverBalanceAfter;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    protected IdempotencyRecord() {
    }
    public static IdempotencyRecord createForTest(
            String requestHash
    ) {
        IdempotencyRecord record = new IdempotencyRecord();

        record.requestHash = requestHash;
        record.status = "PROCESSING";

        return record;
    }

    public void complete(
            Long transactionId,
            Long fromAccountId,
            Long toAccountId,
            Long amountPaise,
            Long senderBalanceAfter,
            Long receiverBalanceAfter) {

        this.transactionId = transactionId;
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amountPaise = amountPaise;
        this.senderBalanceAfter = senderBalanceAfter;
        this.receiverBalanceAfter = receiverBalanceAfter;
        this.status = "COMPLETED";
    }

    public String getRequestHash() {
        return requestHash;
    }

    public String getStatus() {
        return status;
    }

    public Long getTransactionId() {
        return transactionId;
    }

    public Long getFromAccountId() {
        return fromAccountId;
    }

    public Long getToAccountId() {
        return toAccountId;
    }

    public Long getAmountPaise() {
        return amountPaise;
    }

    public Long getSenderBalanceAfter() {
        return senderBalanceAfter;
    }

    public Long getReceiverBalanceAfter() {
        return receiverBalanceAfter;
    }
}
