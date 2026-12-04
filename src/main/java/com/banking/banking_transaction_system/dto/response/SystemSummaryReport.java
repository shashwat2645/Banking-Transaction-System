package com.banking.banking_transaction_system.dto.response;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemSummaryReport {
    private long totalCustomers;
    private long totalAccounts;
    private long activeAccounts;
    private BigDecimal totalSystemBalance;
    private long totalTransactions;
    private long successfulTransactions;
    private long failedTransactions;
    private BigDecimal totalSuccessfulVolume;
}
