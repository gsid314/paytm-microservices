package com.paytm.fraud.repository;

import com.paytm.fraud.domain.VelocityRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Repository
public interface VelocityRecordRepository extends JpaRepository<VelocityRecord, Long> {

    @Query("SELECT COUNT(v) FROM VelocityRecord v WHERE v.userId = :userId AND v.createdAt >= :since")
    long countBySenderInWindow(@Param("userId") String userId, @Param("since") LocalDateTime since);

    @Modifying
    @Transactional
    @Query("DELETE FROM VelocityRecord v WHERE v.createdAt < :cutoff")
    void deleteOlderThan(@Param("cutoff") LocalDateTime cutoff);
}
