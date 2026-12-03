package com.banking.banking_transaction_system.integration;

import com.banking.banking_transaction_system.dto.request.*;
import com.banking.banking_transaction_system.dto.response.AccountResponse;
import com.banking.banking_transaction_system.dto.response.CustomerResponse;
import com.banking.banking_transaction_system.dto.response.SimulationResult;
import com.banking.banking_transaction_system.enums.AccountType;
import com.banking.banking_transaction_system.simulation.TransactionLoadSimulator;
import com.banking.banking_transaction_system.service.AccountService;
import com.banking.banking_transaction_system.service.CustomerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ConcurrencyIntegrationTest {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionLoadSimulator loadSimulator;

    private CustomerResponse createUniqueCustomer() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String phone = "9" + String.format("%09d", Math.abs(suffix.hashCode()) % 1_000_000_000);
        return customerService.createCustomer(CreateCustomerRequest.builder()
                .fullName("Concurrency User " + suffix)
                .email("conc-" + suffix + "@bank.com")
                .phoneNumber(phone)
                .address("Test City")
                .build());
    }

    @Test
    void mandatoryScenario_ConcurrentWithdrawalsOf7000And5000_From10000_BothMustNotSucceed() throws InterruptedException {
        CustomerResponse customer = createUniqueCustomer();
        AccountResponse account = accountService.createAccount(CreateAccountRequest.builder()
                .customerId(customer.getId())
                .accountType(AccountType.SAVINGS)
                .initialDeposit(new BigDecimal("10000.00"))
                .build());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        Runnable withdraw7000 = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                accountService.withdraw(new WithdrawRequest(account.getAccountNumber(), new BigDecimal("7000.00")));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        };

        Runnable withdraw5000 = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                accountService.withdraw(new WithdrawRequest(account.getAccountNumber(), new BigDecimal("5000.00")));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(withdraw7000);
        executor.submit(withdraw5000);

        readyLatch.await();
        startLatch.countDown(); // Fire both withdrawals at the exact same instant
        doneLatch.await(15, TimeUnit.SECONDS);
        executor.shutdown();

        BigDecimal finalBalance = accountService.getAccount(account.getAccountNumber()).getBalance();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);
        assertThat(finalBalance).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        assertThat(finalBalance).isIn(new BigDecimal("3000.00"), new BigDecimal("5000.00"));
    }

    @Test
    void concurrentBidirectionalTransfers_NoDeadlocksAndExactBalanceConservation() throws InterruptedException {
        CustomerResponse customer = createUniqueCustomer();
        AccountResponse accA = accountService.createAccount(CreateAccountRequest.builder()
                .customerId(customer.getId())
                .accountType(AccountType.SAVINGS)
                .initialDeposit(new BigDecimal("50000.00"))
                .build());

        AccountResponse accB = accountService.createAccount(CreateAccountRequest.builder()
                .customerId(customer.getId())
                .accountType(AccountType.CURRENT)
                .initialDeposit(new BigDecimal("50000.00"))
                .build());

        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final boolean aToB = (i % 2 == 0);
            executor.submit(() -> {
                try {
                    startLatch.await();
                    TransferRequest req = TransferRequest.builder()
                            .fromAccountNumber(aToB ? accA.getAccountNumber() : accB.getAccountNumber())
                            .toAccountNumber(aToB ? accB.getAccountNumber() : accA.getAccountNumber())
                            .amount(new BigDecimal("100.00"))
                            .build();
                    accountService.transfer("bi-" + UUID.randomUUID(), req);
                    successCount.incrementAndGet();
                } catch (Exception ignored) {
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();
        assertThat(successCount.get()).isEqualTo(threadCount);

        BigDecimal balanceA = accountService.getAccount(accA.getAccountNumber()).getBalance();
        BigDecimal balanceB = accountService.getAccount(accB.getAccountNumber()).getBalance();

        assertThat(balanceA).isEqualByComparingTo("50000.00");
        assertThat(balanceB).isEqualByComparingTo("50000.00");
        assertThat(balanceA.add(balanceB)).isEqualByComparingTo("100000.00");
    }

    @Test
    void concurrentIdempotentTransfers_WithSameKey_UpdatesBalanceOnlyOnce() throws InterruptedException {
        CustomerResponse customer = createUniqueCustomer();
        AccountResponse accA = accountService.createAccount(CreateAccountRequest.builder()
                .customerId(customer.getId())
                .accountType(AccountType.SAVINGS)
                .initialDeposit(new BigDecimal("10000.00"))
                .build());

        AccountResponse accB = accountService.createAccount(CreateAccountRequest.builder()
                .customerId(customer.getId())
                .accountType(AccountType.CURRENT)
                .initialDeposit(new BigDecimal("1000.00"))
                .build());

        String sharedKey = "concurrent-idem-" + UUID.randomUUID();
        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    accountService.transfer(sharedKey, TransferRequest.builder()
                            .fromAccountNumber(accA.getAccountNumber())
                            .toAccountNumber(accB.getAccountNumber())
                            .amount(new BigDecimal("1000.00"))
                            .build());
                } catch (Exception ignored) {
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await(20, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(accountService.getAccount(accA.getAccountNumber()).getBalance())
                .isEqualByComparingTo("9000.00");
        assertThat(accountService.getAccount(accB.getAccountNumber()).getBalance())
                .isEqualByComparingTo("2000.00");
    }

    @Test
    void loadSimulator_200MixedTransactions_Across10Threads_MaintainsConsistency() throws InterruptedException {
        CustomerResponse customer = createUniqueCustomer();
        List<String> accounts = List.of(
                accountService.createAccount(CreateAccountRequest.builder()
                        .customerId(customer.getId())
                        .accountType(AccountType.SAVINGS)
                        .initialDeposit(new BigDecimal("20000.00"))
                        .build()).getAccountNumber(),
                accountService.createAccount(CreateAccountRequest.builder()
                        .customerId(customer.getId())
                        .accountType(AccountType.SAVINGS)
                        .initialDeposit(new BigDecimal("20000.00"))
                        .build()).getAccountNumber(),
                accountService.createAccount(CreateAccountRequest.builder()
                        .customerId(customer.getId())
                        .accountType(AccountType.CURRENT)
                        .initialDeposit(new BigDecimal("20000.00"))
                        .build()).getAccountNumber()
        );

        SimulationResult result = loadSimulator.runSimulation(accounts, 200, 10);

        assertThat(result.isBalanceConsistent()).isTrue();
        assertThat(result.getSuccessfulTransactions()).isEqualTo(200);
        assertThat(result.getFailedTransactions()).isZero();
    }
}