package com.banking.banking_transaction_system.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchTransferResponse {

    private int totalSubmitted;
    private int successfulCount;
    private int failedCount;
    private long executionDurationMs;
    private List<TransferExecutionResult> results;
}