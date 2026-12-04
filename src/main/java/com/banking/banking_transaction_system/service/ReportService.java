package com.banking.banking_transaction_system.service;

import com.banking.banking_transaction_system.dto.response.*;
import com.banking.banking_transaction_system.enums.TransactionStatus;
import com.banking.banking_transaction_system.enums.TransactionType;

import java.time.LocalDateTime;
import java.util.List;

public interface ReportService {

    SystemSummaryReport getSystemSummary();

    List<DailyTransactionReport> getDailyTransactionReport(int days);

    List<TransactionBreakdownReport> getTransactionBreakdown();

    List<TopAccountReport> getTopAccounts(int limit);

    PagedResponse<TransactionResponse> searchTransactions(
            String accountNumber,
            TransactionType type,
            TransactionStatus status,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            int page,
            int size
    );
}
