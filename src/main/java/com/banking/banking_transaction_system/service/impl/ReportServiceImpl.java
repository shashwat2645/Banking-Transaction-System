package com.banking.banking_transaction_system.service.impl;

import com.banking.banking_transaction_system.dto.response.*;
import com.banking.banking_transaction_system.entity.Transaction;
import com.banking.banking_transaction_system.enums.AccountStatus;
import com.banking.banking_transaction_system.enums.AccountType;
import com.banking.banking_transaction_system.enums.TransactionStatus;
import com.banking.banking_transaction_system.enums.TransactionType;
import com.banking.banking_transaction_system.repository.AccountRepository;
import com.banking.banking_transaction_system.repository.CustomerRepository;
import com.banking.banking_transaction_system.repository.TransactionRepository;
import com.banking.banking_transaction_system.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportServiceImpl implements ReportService {

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    @Override
    public SystemSummaryReport getSystemSummary() {
        long totalCustomers = customerRepository.count();
        long totalAccounts = accountRepository.count();
        long activeAccounts = accountRepository.countByStatus(AccountStatus.ACTIVE);
        BigDecimal totalBalance = accountRepository.sumTotalBalance();

        long totalTransactions = transactionRepository.count();
        long successfulTransactions = transactionRepository.countByTransactionStatus(TransactionStatus.SUCCESS);
        long failedTransactions = transactionRepository.countByTransactionStatus(TransactionStatus.FAILED);
        BigDecimal totalSuccessfulVolume = transactionRepository.sumAmountByStatus(TransactionStatus.SUCCESS);

        return SystemSummaryReport.builder()
                .totalCustomers(totalCustomers)
                .totalAccounts(totalAccounts)
                .activeAccounts(activeAccounts)
                .totalSystemBalance(totalBalance != null ? totalBalance : BigDecimal.ZERO)
                .totalTransactions(totalTransactions)
                .successfulTransactions(successfulTransactions)
                .failedTransactions(failedTransactions)
                .totalSuccessfulVolume(totalSuccessfulVolume != null ? totalSuccessfulVolume : BigDecimal.ZERO)
                .build();
    }

    @Override
    public List<DailyTransactionReport> getDailyTransactionReport(int days) {
        int clampedDays = Math.max(1, Math.min(days, 365));
        LocalDateTime since = LocalDateTime.now().minusDays(clampedDays);

        return transactionRepository.getDailyTransactionStats(since).stream()
                .map(row -> DailyTransactionReport.builder()
                        .date(toLocalDate(row[0]))
                        .transactionType(TransactionType.valueOf(row[1].toString()))
                        .transactionStatus(TransactionStatus.valueOf(row[2].toString()))
                        .transactionCount(((Number) row[3]).longValue())
                        .totalAmount(toBigDecimal(row[4]))
                        .build())
                .toList();
    }

    @Override
    public List<TransactionBreakdownReport> getTransactionBreakdown() {
        return transactionRepository.getTransactionBreakdown().stream()
                .map(row -> TransactionBreakdownReport.builder()
                        .transactionType((TransactionType) row[0])
                        .transactionStatus((TransactionStatus) row[1])
                        .count(((Number) row[2]).longValue())
                        .totalAmount(toBigDecimal(row[3]))
                        .build())
                .toList();
    }

    @Override
    public List<TopAccountReport> getTopAccounts(int limit) {
        int clampedLimit = Math.max(1, Math.min(limit, 100));

        return accountRepository.findTopAccountsByVolume(clampedLimit).stream()
                .map(row -> TopAccountReport.builder()
                        .accountNumber(row[0].toString())
                        .accountType(AccountType.valueOf(row[1].toString()))
                        .status(AccountStatus.valueOf(row[2].toString()))
                        .balance(toBigDecimal(row[3]))
                        .transactionCount(((Number) row[4]).longValue())
                        .totalVolume(toBigDecimal(row[5]))
                        .build())
                .toList();
    }

    @Override
    public PagedResponse<TransactionResponse> searchTransactions(
            String accountNumber,
            TransactionType type,
            TransactionStatus status,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            int page,
            int size) {

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<Transaction> txPage = transactionRepository.searchTransactions(
                accountNumber, type, status, fromDate, toDate, pageable);

        List<TransactionResponse> content = txPage.getContent().stream()
                .map(this::mapToTransactionResponse)
                .toList();

        return PagedResponse.<TransactionResponse>builder()
                .content(content)
                .page(txPage.getNumber())
                .size(txPage.getSize())
                .totalElements(txPage.getTotalElements())
                .totalPages(txPage.getTotalPages())
                .last(txPage.isLast())
                .build();
    }

    private TransactionResponse mapToTransactionResponse(Transaction transaction) {
        return TransactionResponse.builder()
                .transactionId(transaction.getTransactionId())
                .fromAccountNumber(transaction.getFromAccount() != null ? transaction.getFromAccount().getAccountNumber() : null)
                .toAccountNumber(transaction.getToAccount() != null ? transaction.getToAccount().getAccountNumber() : null)
                .amount(transaction.getAmount())
                .transactionType(transaction.getTransactionType())
                .transactionStatus(transaction.getTransactionStatus())
                .description(transaction.getDescription())
                .createdAt(transaction.getCreatedAt())
                .build();
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate localDate) {
            return localDate;
        }
        if (value instanceof Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return LocalDate.parse(value.toString());
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        return new BigDecimal(value.toString());
    }
}
