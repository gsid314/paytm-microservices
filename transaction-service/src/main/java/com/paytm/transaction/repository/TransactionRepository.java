package com.paytm.transaction.repository;

import com.paytm.transaction.entity.Transaction;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;
import java.time.OffsetDateTime;
import java.util.*;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    Optional<Transaction> findByIdempotencyKey(String idempotencyKey);

    @Query("""
        SELECT t FROM Transaction t
        WHERE (t.senderUserId = :userId OR t.receiverUserId = :userId)
          AND (:from IS NULL OR t.createdAt >= :from)
          AND (:to   IS NULL OR t.createdAt <= :to)
        ORDER BY t.createdAt DESC
        """)
    Page<Transaction> findByUserId(UUID userId,
                                   OffsetDateTime from,
                                   OffsetDateTime to,
                                   Pageable pageable);
}
