package com.banking.banking_transaction_system.service;

import com.banking.banking_transaction_system.dto.request.BatchTransferRequest;
import com.banking.banking_transaction_system.dto.request.TransferRequest;
import com.banking.banking_transaction_system.dto.response.BatchTransferResponse;
import com.banking.banking_transaction_system.dto.response.TransferResponse;

import java.util.concurrent.CompletableFuture;

public interface AsyncTransferService {

    CompletableFuture<TransferResponse> executeAsyncTransfer(String idempotencyKey, TransferRequest request);

    BatchTransferResponse executeBatchTransfersConcurrently(BatchTransferRequest batchRequest);
}