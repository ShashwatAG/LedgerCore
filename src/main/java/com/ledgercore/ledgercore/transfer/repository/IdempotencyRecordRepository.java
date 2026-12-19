package com.ledgercore.ledgercore.transfer.repository;
import com.ledgercore.ledgercore.transfer.entity.IdempotencyRecord;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, String> {
    @Modifying
    @Query(value = """
        INSERT INTO idempotency_records (
            idempotency_key,
            request_hash,
            status
        )
        VALUES (
            :key,
            :requestHash,
            'PROCESSING'
        )
        ON CONFLICT (idempotency_key) DO NOTHING
        """, nativeQuery = true)
    int insertIfAbsent(
            @Param("key") String key,
            @Param("requestHash") String requestHash
    );
}
