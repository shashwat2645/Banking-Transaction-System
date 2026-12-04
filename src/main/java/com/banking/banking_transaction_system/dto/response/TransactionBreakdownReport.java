package com.banking.banking_transaction_system.dto.response;

import com.banking.banking_transaction_system.enums.TransactionStatus;
import com.banking.banking_transaction_system.enums.TransactionType;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionBreakdownReport {
    private TransactionType transactionType;
    private TransactionStatus transactionStatus;
    private long count;
    private BigDecimal totalAmount;
}
