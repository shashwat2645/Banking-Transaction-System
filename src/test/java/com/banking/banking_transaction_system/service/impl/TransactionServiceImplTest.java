package com.banking.banking_transaction_system.service.impl;

import com.banking.banking_transaction_system.dto.response.TransactionResponse;
import com.banking.banking_transaction_system.entity.Account;
import com.banking.banking_transaction_system.entity.Transaction;
import com.banking.banking_transaction_system.enums.TransactionStatus;
import com.banking.banking_transaction_system.enums.TransactionType;
import com.banking.banking_transaction_system.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceImplTest {

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private TransactionServiceImpl transactionService;

    @Test
    void recordTransaction_Success() {
        Account from = Account.builder().accountNumber("1000000001").build();
        Account to = Account.builder().accountNumber("1000000002").build();

        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction tx = inv.getArgument(0);
            tx.setCreatedAt(LocalDateTime.now());
            return tx;
        });

        TransactionResponse response = transactionService.recordTransaction(
                from, to, new BigDecimal("500.00"),
                TransactionType.TRANSFER, TransactionStatus.SUCCESS, "Fund transfer"
        );

        assertThat(response.getTransactionId()).isNotBlank();
        assertThat(response.getFromAccountNumber()).isEqualTo("1000000001");
        assertThat(response.getToAccountNumber()).isEqualTo("1000000002");
        assertThat(response.getAmount()).isEqualByComparingTo("500.00");
        assertThat(response.getTransactionStatus()).isEqualTo(TransactionStatus.SUCCESS);
    }

    @Test
    void getAllTransactions_HandlesDepositAndTransferCorrectly() {
        Account acc = Account.builder().accountNumber("1000000001").build();

        Transaction depositTx = Transaction.builder()
                .transactionId("tx-1")
                .fromAccount(null)
                .toAccount(acc)
                .amount(new BigDecimal("1000.00"))
                .transactionType(TransactionType.DEPOSIT)
                .transactionStatus(TransactionStatus.SUCCESS)
                .description("Cash deposit")
                .createdAt(LocalDateTime.now())
                .build();

        when(transactionRepository.findAll()).thenReturn(List.of(depositTx));

        List<TransactionResponse> results = transactionService.getAllTransactions();

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getFromAccountNumber()).isNull();
        assertThat(results.get(0).getToAccountNumber()).isEqualTo("1000000001");
    }
}