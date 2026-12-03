package com.banking.banking_transaction_system.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SimulationResult {

    private int threadCount;
    private int totalTransactions;
    private int successfulTransactions;
    private int failedTransactions;
    private long totalDurationMs;
    private double transactionsPerSecond;
    private BigDecimal expectedTotalBalance;
    private BigDecimal actualTotalBalance;
    private boolean balanceConsistent;
}