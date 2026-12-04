package com.banking.banking_transaction_system.repository;

import com.banking.banking_transaction_system.entity.Transaction;
import com.banking.banking_transaction_system.enums.TransactionStatus;
import com.banking.banking_transaction_system.enums.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    Optional<Transaction> findByTransactionId(String transactionId);

    boolean existsByTransactionId(String transactionId);

    long countByTransactionStatus(TransactionStatus status);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t WHERE t.transactionStatus = :status")
    BigDecimal sumAmountByStatus(@Param("status") TransactionStatus status);

    @Query("""
            SELECT t.transactionType, t.transactionStatus, COUNT(t), COALESCE(SUM(t.amount), 0)
            FROM Transaction t
            GROUP BY t.transactionType, t.transactionStatus
            """)
    List<Object[]> getTransactionBreakdown();

    @Query(value = """
            SELECT DATE(t.created_at)         AS tx_date,
                   t.transaction_type         AS tx_type,
                   t.transaction_status       AS tx_status,
                   COUNT(*)                   AS tx_count,
                   COALESCE(SUM(t.amount), 0) AS total_amount
            FROM transactions t
            WHERE t.created_at >= :since
            GROUP BY DATE(t.created_at), t.transaction_type, t.transaction_status
            ORDER BY tx_date DESC
            """, nativeQuery = true)
    List<Object[]> getDailyTransactionStats(@Param("since") LocalDateTime since);

    @Query("""
            SELECT t FROM Transaction t
            LEFT JOIN t.fromAccount fa
            LEFT JOIN t.toAccount ta
            WHERE (:accountNumber IS NULL OR fa.accountNumber = :accountNumber OR ta.accountNumber = :accountNumber)
              AND (:type IS NULL OR t.transactionType = :type)
              AND (:status IS NULL OR t.transactionStatus = :status)
              AND (:fromDate IS NULL OR t.createdAt >= :fromDate)
              AND (:toDate IS NULL OR t.createdAt <= :toDate)
            """)
    Page<Transaction> searchTransactions(
            @Param("accountNumber") String accountNumber,
            @Param("type") TransactionType type,
            @Param("status") TransactionStatus status,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );
}
