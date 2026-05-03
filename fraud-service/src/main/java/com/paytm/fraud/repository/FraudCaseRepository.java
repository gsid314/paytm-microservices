package com.paytm.fraud.repository;

import com.paytm.fraud.domain.FraudCase;
import com.paytm.fraud.domain.FraudStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudCaseRepository extends JpaRepository<FraudCase, Long> {
    Optional<FraudCase> findByTransactionId(String transactionId);
    boolean existsByTransactionId(String transactionId);
    List<FraudCase> findByStatusOrderByCreatedAtDesc(FraudStatus status);
}
