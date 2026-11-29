package com.banking.banking_transaction_system.dto.request;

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
public class BatchTransferItem {

    private String idempotencyKey;
    private String fromAccountNumber;
    private String toAccountNumber;
    private BigDecimal amount;
}