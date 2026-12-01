package com.banking.banking_transaction_system.service.impl;

import com.banking.banking_transaction_system.dto.request.CreateAccountRequest;
import com.banking.banking_transaction_system.dto.request.DepositRequest;
import com.banking.banking_transaction_system.dto.request.TransferRequest;
import com.banking.banking_transaction_system.dto.request.WithdrawRequest;
import com.banking.banking_transaction_system.dto.response.AccountResponse;
import com.banking.banking_transaction_system.dto.response.TransferResponse;
import com.banking.banking_transaction_system.entity.Account;
import com.banking.banking_transaction_system.entity.Customer;
import com.banking.banking_transaction_system.entity.IdempotencyRecord;
import com.banking.banking_transaction_system.enums.AccountStatus;
import com.banking.banking_transaction_system.enums.AccountType;
import com.banking.banking_transaction_system.enums.IdempotencyStatus;
import com.banking.banking_transaction_system.enums.TransactionStatus;
import com.banking.banking_transaction_system.enums.TransactionType;
import com.banking.banking_transaction_system.exception.*;
import com.banking.banking_transaction_system.repository.AccountRepository;
import com.banking.banking_transaction_system.repository.CustomerRepository;
import com.banking.banking_transaction_system.service.IdempotencyService;
import com.banking.banking_transaction_system.service.TransactionService;
import com.banking.banking_transaction_system.util.HashUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private TransactionService transactionService;

    @Mock
    private IdempotencyService idempotencyService;

    @InjectMocks
    private AccountServiceImpl accountService;

    private Customer customer;
    private Account acc1;
    private Account acc2;

    @BeforeEach
    void setUp() {
        customer = Customer.builder()
                .id(1L)
                .fullName("Shashwat Singh")
                .email("shashwat@example.com")
                .phoneNumber("9999999999")
                .build();

        acc1 = Account.builder()
                .id(1L)
                .accountNumber("1000000001")
                .accountType(AccountType.SAVINGS)
                .balance(new BigDecimal("10000.00"))
                .status(AccountStatus.ACTIVE)
                .customer(customer)
                .build();

        acc2 = Account.builder()
                .id(2L)
                .accountNumber("1000000002")
                .accountType(AccountType.CURRENT)
                .balance(new BigDecimal("5000.00"))
                .status(AccountStatus.ACTIVE)
                .customer(customer)
                .build();
    }

    @Test
    void createAccount_Success() {
        CreateAccountRequest request = CreateAccountRequest.builder()
                .customerId(1L)
                .accountType(AccountType.SAVINGS)
                .initialDeposit(new BigDecimal("1000.00"))
                .build();

        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountResponse response = accountService.createAccount(request);

        assertThat(response.getBalance()).isEqualByComparingTo("1000.00");
        assertThat(response.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        verify(accountRepository).save(any(Account.class));
    }

    @Test
    void createAccount_CustomerNotFound_ThrowsException() {
        CreateAccountRequest request = CreateAccountRequest.builder()
                .customerId(99L)
                .accountType(AccountType.SAVINGS)
                .initialDeposit(BigDecimal.TEN)
                .build();

        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.createAccount(request))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void deposit_Success() {
        DepositRequest request = new DepositRequest("1000000001", new BigDecimal("2500.00"));

        when(accountRepository.findByAccountNumberWithLock("1000000001")).thenReturn(Optional.of(acc1));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountResponse response = accountService.deposit(request);

        assertThat(response.getBalance()).isEqualByComparingTo("12500.00");
        verify(transactionService).recordTransaction(
                eq(null), any(Account.class), eq(new BigDecimal("2500.00")),
                eq(TransactionType.DEPOSIT), eq(TransactionStatus.SUCCESS), anyString()
        );
    }

    @Test
    void deposit_InactiveAccount_ThrowsAccountInactiveException() {
        acc1.setStatus(AccountStatus.BLOCKED);
        DepositRequest request = new DepositRequest("1000000001", new BigDecimal("500.00"));

        when(accountRepository.findByAccountNumberWithLock("1000000001")).thenReturn(Optional.of(acc1));

        assertThatThrownBy(() -> accountService.deposit(request))
                .isInstanceOf(AccountInactiveException.class);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void withdraw_Success() {
        WithdrawRequest request = new WithdrawRequest("1000000001", new BigDecimal("3000.00"));

        when(accountRepository.findByAccountNumberWithLock("1000000001")).thenReturn(Optional.of(acc1));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountResponse response = accountService.withdraw(request);

        assertThat(response.getBalance()).isEqualByComparingTo("7000.00");
        verify(transactionService).recordTransaction(
                any(Account.class), eq(null), eq(new BigDecimal("3000.00")),
                eq(TransactionType.WITHDRAW), eq(TransactionStatus.SUCCESS), anyString()
        );
    }

    @Test
    void withdraw_InsufficientBalance_ThrowsException() {
        WithdrawRequest request = new WithdrawRequest("1000000001", new BigDecimal("15000.00"));

        when(accountRepository.findByAccountNumberWithLock("1000000001")).thenReturn(Optional.of(acc1));

        assertThatThrownBy(() -> accountService.withdraw(request))
                .isInstanceOf(InsufficientBalanceException.class);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void transfer_Success_AcquiresLocksInDeterministicOrder() {
        // Transfer from larger account number (1000000002) to smaller (1000000001)
        // Must still lock 1000000001 FIRST to prevent deadlocks
        TransferRequest request = TransferRequest.builder()
                .fromAccountNumber("1000000002")
                .toAccountNumber("1000000001")
                .amount(new BigDecimal("1000.00"))
                .build();

        when(idempotencyService.findByKey("key-1")).thenReturn(Optional.empty());
        when(accountRepository.findByAccountNumberWithLock("1000000001")).thenReturn(Optional.of(acc1));
        when(accountRepository.findByAccountNumberWithLock("1000000002")).thenReturn(Optional.of(acc2));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        TransferResponse response = accountService.transfer("key-1", request);

        assertThat(response.getMessage()).isEqualTo("Transfer completed successfully.");
        assertThat(acc2.getBalance()).isEqualByComparingTo("4000.00");
        assertThat(acc1.getBalance()).isEqualByComparingTo("11000.00");

        // Verify deterministic lock order
        InOrder inOrder = inOrder(accountRepository);
        inOrder.verify(accountRepository).findByAccountNumberWithLock("1000000001");
        inOrder.verify(accountRepository).findByAccountNumberWithLock("1000000002");

        verify(idempotencyService).save(any(IdempotencyRecord.class));
    }

    @Test
    void transfer_SameAccount_ThrowsInvalidTransferException() {
        TransferRequest request = TransferRequest.builder()
                .fromAccountNumber("1000000001")
                .toAccountNumber("1000000001")
                .amount(new BigDecimal("500.00"))
                .build();

        assertThatThrownBy(() -> accountService.transfer("key-same", request))
                .isInstanceOf(InvalidTransferException.class);
    }

    @Test
    void transfer_IdempotentReplay_ReturnsCachedResponseWithoutUpdatingBalances() {
        TransferRequest request = TransferRequest.builder()
                .fromAccountNumber("1000000001")
                .toAccountNumber("1000000002")
                .amount(new BigDecimal("1000.00"))
                .build();

        String hash = HashUtil.generateHash("1000000001|1000000002|1000.00");
        IdempotencyRecord existing = IdempotencyRecord.builder()
                .idempotencyKey("key-replay")
                .requestHash(hash)
                .status(IdempotencyStatus.COMPLETED)
                .build();

        when(idempotencyService.findByKey("key-replay")).thenReturn(Optional.of(existing));

        TransferResponse response = accountService.transfer("key-replay", request);

        assertThat(response.getMessage()).isEqualTo("Request already processed.");
        verify(accountRepository, never()).findByAccountNumberWithLock(anyString());
        verify(accountRepository, never()).save(any());
        verify(transactionService, never()).recordTransaction(any(), any(), any(), any(), any(), any());
    }

    @Test
    void transfer_IdempotencyKeyReusedWithDifferentPayload_ThrowsException() {
        TransferRequest request = TransferRequest.builder()
                .fromAccountNumber("1000000001")
                .toAccountNumber("1000000002")
                .amount(new BigDecimal("2000.00"))
                .build();

        String oldHash = HashUtil.generateHash("1000000001|1000000002|1000.00");
        IdempotencyRecord existing = IdempotencyRecord.builder()
                .idempotencyKey("key-conflict")
                .requestHash(oldHash)
                .status(IdempotencyStatus.COMPLETED)
                .build();

        when(idempotencyService.findByKey("key-conflict")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> accountService.transfer("key-conflict", request))
                .isInstanceOf(IdempotencyKeyReuseException.class);
    }
}