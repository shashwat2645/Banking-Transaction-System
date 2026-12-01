package com.banking.banking_transaction_system.integration;

import com.banking.banking_transaction_system.dto.request.*;
import com.banking.banking_transaction_system.dto.response.AccountResponse;
import com.banking.banking_transaction_system.dto.response.CustomerResponse;
import com.banking.banking_transaction_system.dto.response.TransferResponse;
import com.banking.banking_transaction_system.enums.AccountType;
import com.banking.banking_transaction_system.exception.IdempotencyKeyReuseException;
import com.banking.banking_transaction_system.service.AccountService;
import com.banking.banking_transaction_system.service.CustomerService;
import com.banking.banking_transaction_system.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class BankingIntegrationTest {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionService transactionService;

    @Test
    void fullBankingFlow_AndIdempotency_EndToEnd() {
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 6);

        // 1. Create Customer
        CustomerResponse customer = customerService.createCustomer(CreateCustomerRequest.builder()
                .fullName("Integration Test User")
                .email("test-" + uniqueSuffix + "@bank.com")
                .phoneNumber("98" + Math.abs(uniqueSuffix.hashCode() % 100000000))
                .address("Mumbai")
                .build());

        // 2. Create 2 Accounts
        AccountResponse accA = accountService.createAccount(CreateAccountRequest.builder()
                .customerId(customer.getId())
                .accountType(AccountType.SAVINGS)
                .initialDeposit(new BigDecimal("10000.00"))
                .build());

        AccountResponse accB = accountService.createAccount(CreateAccountRequest.builder()
                .customerId(customer.getId())
                .accountType(AccountType.CURRENT)
                .initialDeposit(new BigDecimal("2000.00"))
                .build());

        // 3. Deposit into Account A (+1000 => 11000)
        accountService.deposit(new DepositRequest(accA.getAccountNumber(), new BigDecimal("1000.00")));

        // 4. Withdraw from Account A (-500 => 10500)
        accountService.withdraw(new WithdrawRequest(accA.getAccountNumber(), new BigDecimal("500.00")));

        // 5. Transfer from A to B (2500 => A=8000, B=4500)
        String idempotencyKey = "it-key-" + uniqueSuffix;
        TransferRequest transferReq = TransferRequest.builder()
                .fromAccountNumber(accA.getAccountNumber())
                .toAccountNumber(accB.getAccountNumber())
                .amount(new BigDecimal("2500.00"))
                .build();

        TransferResponse firstTransfer = accountService.transfer(idempotencyKey, transferReq);
        assertThat(firstTransfer.getMessage()).isEqualTo("Transfer completed successfully.");

        // 6. Replay exact same Idempotency-Key -> Must NOT transfer again
        TransferResponse replayTransfer = accountService.transfer(idempotencyKey, transferReq);
        assertThat(replayTransfer.getMessage()).isEqualTo("Request already processed.");

        // Verify final balances
        assertThat(accountService.getAccount(accA.getAccountNumber()).getBalance())
                .isEqualByComparingTo("8000.00");
        assertThat(accountService.getAccount(accB.getAccountNumber()).getBalance())
                .isEqualByComparingTo("4500.00");

        // 7. Reusing same Idempotency-Key with different amount -> Must fail
        TransferRequest tamperedReq = TransferRequest.builder()
                .fromAccountNumber(accA.getAccountNumber())
                .toAccountNumber(accB.getAccountNumber())
                .amount(new BigDecimal("9999.00"))
                .build();

        assertThatThrownBy(() -> accountService.transfer(idempotencyKey, tamperedReq))
                .isInstanceOf(IdempotencyKeyReuseException.class);

        // 8. Verify transactions were recorded
        assertThat(transactionService.getAllTransactions()).isNotEmpty();
    }
}