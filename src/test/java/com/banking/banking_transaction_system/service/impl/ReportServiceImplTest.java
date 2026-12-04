package com.banking.banking_transaction_system.service.impl;

import com.banking.banking_transaction_system.dto.response.*;
import com.banking.banking_transaction_system.entity.Account;
import com.banking.banking_transaction_system.entity.Transaction;
import com.banking.banking_transaction_system.enums.AccountStatus;
import com.banking.banking_transaction_system.enums.AccountType;
import com.banking.banking_transaction_system.enums.TransactionStatus;
import com.banking.banking_transaction_system.enums.TransactionType;
import com.banking.banking_transaction_system.repository.AccountRepository;
import com.banking.banking_transaction_system.repository.CustomerRepository;
import com.banking.banking_transaction_system.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceImplTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private ReportServiceImpl reportService;

    @Test
    void getSystemSummary_ReturnsAggregatedMetrics() {
        when(customerRepository.count()).thenReturn(10L);
        when(accountRepository.count()).thenReturn(15L);
        when(accountRepository.countByStatus(AccountStatus.ACTIVE)).thenReturn(12L);
        when(accountRepository.sumTotalBalance()).thenReturn(new BigDecimal("250000.00"));
        when(transactionRepository.count()).thenReturn(100L);
        when(transactionRepository.countByTransactionStatus(TransactionStatus.SUCCESS)).thenReturn(95L);
        when(transactionRepository.countByTransactionStatus(TransactionStatus.FAILED)).thenReturn(5L);
        when(transactionRepository.sumAmountByStatus(TransactionStatus.SUCCESS)).thenReturn(new BigDecimal("120000.00"));

        SystemSummaryReport summary = reportService.getSystemSummary();

        assertThat(summary.getTotalCustomers()).isEqualTo(10L);
        assertThat(summary.getTotalAccounts()).isEqualTo(15L);
        assertThat(summary.getActiveAccounts()).isEqualTo(12L);
        assertThat(summary.getTotalSystemBalance()).isEqualByComparingTo("250000.00");
        assertThat(summary.getTotalTransactions()).isEqualTo(100L);
        assertThat(summary.getSuccessfulTransactions()).isEqualTo(95L);
        assertThat(summary.getFailedTransactions()).isEqualTo(5L);
        assertThat(summary.getTotalSuccessfulVolume()).isEqualByComparingTo("120000.00");
    }

    @Test
    void getDailyTransactionReport_MapsNativeRowsCorrectly() {
        Object[] row = new Object[]{
                Date.valueOf(LocalDate.of(2026, 12, 4)),
                "TRANSFER",
                "SUCCESS",
                42L,
                new BigDecimal("15000.50")
        };
        when(transactionRepository.getDailyTransactionStats(any(LocalDateTime.class)))
                .thenReturn(List.<Object[]>of(row));

        List<DailyTransactionReport> report = reportService.getDailyTransactionReport(7);

        assertThat(report).hasSize(1);
        assertThat(report.getFirst().getDate()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(report.getFirst().getTransactionType()).isEqualTo(TransactionType.TRANSFER);
        assertThat(report.getFirst().getTransactionStatus()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(report.getFirst().getTransactionCount()).isEqualTo(42L);
        assertThat(report.getFirst().getTotalAmount()).isEqualByComparingTo("15000.50");
    }

    @Test
    void getTopAccounts_MapsNativeRowsCorrectly() {
        Object[] row = new Object[]{
                "1000000001",
                "SAVINGS",
                "ACTIVE",
                new BigDecimal("50000.00"),
                18L,
                new BigDecimal("75000.00")
        };
        when(accountRepository.findTopAccountsByVolume(5)).thenReturn(List.<Object[]>of(row));

        List<TopAccountReport> topAccounts = reportService.getTopAccounts(5);

        assertThat(topAccounts).hasSize(1);
        assertThat(topAccounts.getFirst().getAccountNumber()).isEqualTo("1000000001");
        assertThat(topAccounts.getFirst().getAccountType()).isEqualTo(AccountType.SAVINGS);
        assertThat(topAccounts.getFirst().getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(topAccounts.getFirst().getTransactionCount()).isEqualTo(18L);
        assertThat(topAccounts.getFirst().getTotalVolume()).isEqualByComparingTo("75000.00");
    }

    @Test
    void searchTransactions_ReturnsPagedResponse() {
        Account from = Account.builder().accountNumber("1000000001").build();
        Account to = Account.builder().accountNumber("1000000002").build();
        Transaction tx = Transaction.builder()
                .transactionId("tx-123")
                .fromAccount(from)
                .toAccount(to)
                .amount(new BigDecimal("500.00"))
                .transactionType(TransactionType.TRANSFER)
                .transactionStatus(TransactionStatus.SUCCESS)
                .description("Rent")
                .createdAt(LocalDateTime.now())
                .build();

        Page<Transaction> page = new PageImpl<>(List.of(tx));
        when(transactionRepository.searchTransactions(
                eq("1000000001"), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(page);

        PagedResponse<TransactionResponse> result = reportService.searchTransactions(
                "1000000001", null, null, null, null, 0, 20);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().getTransactionId()).isEqualTo("tx-123");
        assertThat(result.getTotalElements()).isEqualTo(1L);
        assertThat(result.isLast()).isTrue();
    }
}
