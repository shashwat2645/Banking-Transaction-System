package com.banking.banking_transaction_system.dto.response;

import com.banking.banking_transaction_system.enums.TransactionStatus;
import com.banking.banking_transaction_system.enums.TransactionType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyTransactionReport {
    private LocalDate date;
    private TransactionType transactionType;
    private TransactionStatus transactionStatus;
    private long transactionCount;
    private BigDecimal totalAmount;
}
