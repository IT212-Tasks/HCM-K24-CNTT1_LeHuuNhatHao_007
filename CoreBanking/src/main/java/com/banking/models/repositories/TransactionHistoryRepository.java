package com.banking.models.repositories;

import com.banking.models.entities.TransactionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface TransactionHistoryRepository extends JpaRepository<TransactionHistory, Long> {

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM TransactionHistory t " +
           "WHERE t.sourceAccountNumber = :accountNumber " +
           "AND t.transactionTime >= :startTime " +
           "AND t.transactionTime <= :endTime " +
           "AND t.status = 'SUCCESS'")
    BigDecimal calculateTotalAmountToday(
            @Param("accountNumber") String accountNumber,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );
}
