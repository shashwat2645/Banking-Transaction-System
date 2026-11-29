package com.banking.banking_transaction_system.controller;

import com.banking.banking_transaction_system.dto.request.*;
import com.banking.banking_transaction_system.dto.response.AccountResponse;
import com.banking.banking_transaction_system.dto.response.BatchTransferResponse;
import com.banking.banking_transaction_system.dto.response.TransferResponse;
import com.banking.banking_transaction_system.service.AccountService;
import com.banking.banking_transaction_system.service.AsyncTransferService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final AsyncTransferService asyncTransferService;

    public AccountController(AccountService accountService, AsyncTransferService asyncTransferService) {
        this.accountService = accountService;
        this.asyncTransferService = asyncTransferService;
    }

    @PostMapping
    public AccountResponse createAccount(@RequestBody CreateAccountRequest request) {
        return accountService.createAccount(request);
    }

    @GetMapping("/{accountNumber}")
    public AccountResponse getAccount(@PathVariable String accountNumber) {
        return accountService.getAccount(accountNumber);
    }

    @PostMapping("/deposit")
    public AccountResponse deposit(@RequestBody DepositRequest request) {
        return accountService.deposit(request);
    }

    @PostMapping("/withdraw")
    public AccountResponse withdraw(@RequestBody WithdrawRequest request) {
        return accountService.withdraw(request);
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransferResponse> transfer(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody TransferRequest request) {

        TransferResponse response =
                accountService.transfer(idempotencyKey, request);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/transfer/async")
    public CompletableFuture<ResponseEntity<TransferResponse>> transferAsync(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody TransferRequest request) {

        return asyncTransferService.executeAsyncTransfer(idempotencyKey, request)
                .thenApply(ResponseEntity::ok);
    }

    @PostMapping("/transfer/batch")
    public ResponseEntity<BatchTransferResponse> transferBatch(
            @RequestBody BatchTransferRequest request) {

        BatchTransferResponse response =
                asyncTransferService.executeBatchTransfersConcurrently(request);

        return ResponseEntity.ok(response);
    }
}