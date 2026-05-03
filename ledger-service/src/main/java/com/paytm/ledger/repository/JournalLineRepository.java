package com.paytm.ledger.repository;

import com.paytm.ledger.domain.JournalLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface JournalLineRepository extends JpaRepository<JournalLine, Long> {

    List<JournalLine> findByAccount_AccountCodeOrderByCreatedAtDesc(String accountCode);

    /**
     * Net balance = total debits - total credits for an account.
     * For DEBIT-normal accounts (Assets, Expenses): positive = balance.
     * For CREDIT-normal accounts (Liabilities, Revenue): negative value means credit balance.
     */
    @Query("""
        SELECT COALESCE(SUM(jl.debitAmount), 0) - COALESCE(SUM(jl.creditAmount), 0)
        FROM JournalLine jl
        WHERE jl.account.accountCode = :code
          AND jl.journalEntry.status = 'POSTED'
        """)
    BigDecimal netBalance(@Param("code") String accountCode);
}
