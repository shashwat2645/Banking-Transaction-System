package com.banking.banking_transaction_system.simulation;

import com.banking.banking_transaction_system.dto.request.DepositRequest;
import com.banking.banking_transaction_system.dto.request.TransferRequest;
import com.banking.banking_transaction_system.dto.request.WithdrawRequest;
import com.banking.banking_transaction_system.dto.response.SimulationResult;
import com.banking.banking_transaction_system.service.AccountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionLoadSimulator {

    private final AccountService accountService;

    public SimulationResult runSimulation(
            List<String> accountNumbers,
            int totalTransactions,
            int threadCount) throws InterruptedException {

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalTransactions);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        AtomicReference<BigDecimal> netExternalFlow = new AtomicReference<>(BigDecimal.ZERO);

        BigDecimal initialTotalBalance = accountNumbers.stream()
                .map(acc -> accountService.getAccount(acc).getBalance())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        log.info("Starting load simulation: transactions={}, threads={}, accounts={}, initialTotalBalance={}",
                totalTransactions, threadCount, accountNumbers.size(), initialTotalBalance);

        for (int i = 0; i < totalTransactions; i++) {
            final int txIndex = i;
            executor.submit(() -> {
                try {
                    startLatch.await();

                    int opType = txIndex % 3;
                    String acc1 = accountNumbers.get(txIndex % accountNumbers.size());
                    String acc2 = accountNumbers.get((txIndex + 1) % accountNumbers.size());
                    BigDecimal amount = new BigDecimal("10.00");

                    if (opType == 0) {
                        accountService.deposit(new DepositRequest(acc1, amount));
                        netExternalFlow.updateAndGet(val -> val.add(amount));
                    } else if (opType == 1) {
                        accountService.withdraw(new WithdrawRequest(acc1, amount));
                        netExternalFlow.updateAndGet(val -> val.subtract(amount));
                    } else {
                        if (!acc1.equals(acc2)) {
                            String idempotencyKey = "sim-" + UUID.randomUUID();
                            accountService.transfer(idempotencyKey, TransferRequest.builder()
                                    .fromAccountNumber(acc1)
                                    .toAccountNumber(acc2)
                                    .amount(amount)
                                    .build());
                        }
                    }
                    successCount.incrementAndGet();
                } catch (Exception ex) {
                    failureCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        long startTime = System.currentTimeMillis();
        startLatch.countDown(); // Release all worker threads simultaneously
        doneLatch.await();
        long durationMs = Math.max(1, System.currentTimeMillis() - startTime);

        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);

        BigDecimal actualTotalBalance = accountNumbers.stream()
                .map(acc -> accountService.getAccount(acc).getBalance())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal expectedTotalBalance = initialTotalBalance.add(netExternalFlow.get());
        boolean consistent = expectedTotalBalance.compareTo(actualTotalBalance) == 0;
        double tps = (totalTransactions * 1000.0) / durationMs;

        log.info("Simulation complete: threads={}, total={}, success={}, failed={}, durationMs={}, tps={}, consistent={}",
                threadCount, totalTransactions, successCount.get(), failureCount.get(),
                durationMs, String.format("%.2f", tps), consistent);

        return SimulationResult.builder()
                .threadCount(threadCount)
                .totalTransactions(totalTransactions)
                .successfulTransactions(successCount.get())
                .failedTransactions(failureCount.get())
                .totalDurationMs(durationMs)
                .transactionsPerSecond(tps)
                .expectedTotalBalance(expectedTotalBalance)
                .actualTotalBalance(actualTotalBalance)
                .balanceConsistent(consistent)
                .build();
    }
}