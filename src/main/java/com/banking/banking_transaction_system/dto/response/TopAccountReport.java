package com.banking.banking_transaction_system.dto.response;

import com.banking.banking_transaction_system.enums.AccountStatus;
import com.banking.banking_transaction_system.enums.AccountType;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopAccountReport {
    private String accountNumber;
    private AccountType accountType;
    private AccountStatus status;
    private BigDecimal balance;
    private long transactionCount;
    private BigDecimal totalVolume;
}
