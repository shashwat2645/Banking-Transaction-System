package com.banking.banking_transaction_system.repository;

import com.banking.banking_transaction_system.entity.Account;
import com.banking.banking_transaction_system.enums.AccountStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByAccountNumber(String accountNumber);

    boolean existsByAccountNumber(String accountNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.accountNumber = :accountNumber")
    Optional<Account> findByAccountNumberWithLock(@Param("accountNumber") String accountNumber);

    long countByStatus(AccountStatus status);

    @Query("SELECT COALESCE(SUM(a.balance), 0) FROM Account a")
    BigDecimal sumTotalBalance();

    @Query(value = """
            SELECT a.account_number,
                   a.account_type,
                   a.status,
                   a.balance,
                   COUNT(t.id)                AS tx_count,
                   COALESCE(SUM(t.amount), 0) AS total_volume
            FROM accounts a
            LEFT JOIN transactions t
                   ON t.from_account_id = a.id OR t.to_account_id = a.id
            GROUP BY a.id, a.account_number, a.account_type, a.status, a.balance
            ORDER BY total_volume DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Object[]> findTopAccountsByVolume(@Param("limit") int limit);
}