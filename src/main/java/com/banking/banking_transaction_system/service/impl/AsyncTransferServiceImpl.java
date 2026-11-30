package com.banking.banking_transaction_system.service.impl;

import com.banking.banking_transaction_system.dto.request.BatchTransferItem;
import com.banking.banking_transaction_system.dto.request.BatchTransferRequest;
import com.banking.banking_transaction_system.dto.request.TransferRequest;
import com.banking.banking_transaction_system.dto.response.BatchTransferResponse;
import com.banking.banking_transaction_system.dto.response.TransferExecutionResult;
import com.banking.banking_transaction_system.dto.response.TransferResponse;
import com.banking.banking_transaction_system.service.AccountService;
import com.banking.banking_transaction_system.service.AsyncTransferService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

@Slf4j
@Service
public class AsyncTransferServiceImpl implements AsyncTransferService {

    private final AccountService accountService;
    private final ExecutorService executorService;

    public AsyncTransferServiceImpl(
            AccountService accountService,
            @Qualifier("transactionExecutorService") ExecutorService executorService) {
        this.accountService = accountService;
        this.executorService = executorService;
    }

    @Override
    public CompletableFuture<TransferResponse> executeAsyncTransfer(String idempotencyKey, TransferRequest request) {
        log.info("Submitting async transfer task: fromAccount={}, toAccount={}, idempotencyKey={}",
                request.getFromAccountNumber(), request.getToAccountNumber(), idempotencyKey);

        return CompletableFuture.supplyAsync(
                () -> accountService.transfer(idempotencyKey, request),
                executorService
        );
    }

    @Override
    public BatchTransferResponse executeBatchTransfersConcurrently(BatchTransferRequest batchRequest) {
        long startTime = System.currentTimeMillis();
        List<BatchTransferItem> items = batchRequest.getTransfers();

        log.info("Starting concurrent batch transfer: totalItems={}", items.size());

        List<CompletableFuture<TransferExecutionResult>> futures = items.stream()
                .map(item -> CompletableFuture.supplyAsync(() -> processItem(item), executorService))
                .toList();

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        List<TransferExecutionResult> results = futures.stream()
                .map(CompletableFuture::join)
                .toList();

        int successCount = (int) results.stream().filter(TransferExecutionResult::isSuccess).count();
        int failedCount = results.size() - successCount;
        long duration = System.currentTimeMillis() - startTime;

        log.info("Completed batch transfer: total={}, success={}, failed={}, durationMs={}",
                items.size(), successCount, failedCount, duration);

        return BatchTransferResponse.builder()
                .totalSubmitted(items.size())
                .successfulCount(successCount)
                .failedCount(failedCount)
                .executionDurationMs(duration)
                .results(results)
                .build();
    }

    private TransferExecutionResult processItem(BatchTransferItem item) {
        String threadName = Thread.currentThread().getName();
        log.debug("Worker thread [{}] picked up batch item with idempotencyKey={}",
                threadName, item.getIdempotencyKey());

        try {
            TransferRequest transferRequest = TransferRequest.builder()
                    .fromAccountNumber(item.getFromAccountNumber())
                    .toAccountNumber(item.getToAccountNumber())
                    .amount(item.getAmount())
                    .build();

            TransferResponse response = accountService.transfer(item.getIdempotencyKey(), transferRequest);

            return TransferExecutionResult.builder()
                    .idempotencyKey(item.getIdempotencyKey())
                    .fromAccountNumber(item.getFromAccountNumber())
                    .toAccountNumber(item.getToAccountNumber())
                    .amount(item.getAmount())
                    .success(true)
                    .message(response.getMessage())
                    .executedByThread(threadName)
                    .build();

        } catch (Exception ex) {
            log.warn("Batch transfer item failed on thread [{}]: idempotencyKey={}, reason={}",
                    threadName, item.getIdempotencyKey(), ex.getMessage());

            return TransferExecutionResult.builder()
                    .idempotencyKey(item.getIdempotencyKey())
                    .fromAccountNumber(item.getFromAccountNumber())
                    .toAccountNumber(item.getToAccountNumber())
                    .amount(item.getAmount())
                    .success(false)
                    .message(ex.getMessage())
                    .executedByThread(threadName)
                    .build();
        }
    }
}