package com.banking.banking_transaction_system.controller;

import com.banking.banking_transaction_system.dto.response.AccountResponse;
import com.banking.banking_transaction_system.dto.response.TransferResponse;
import com.banking.banking_transaction_system.enums.AccountStatus;
import com.banking.banking_transaction_system.enums.AccountType;
import com.banking.banking_transaction_system.exception.AccountNotFoundException;
import com.banking.banking_transaction_system.exception.IdempotencyKeyReuseException;
import com.banking.banking_transaction_system.exception.InsufficientBalanceException;
import com.banking.banking_transaction_system.service.AccountService;
import com.banking.banking_transaction_system.service.AsyncTransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private AsyncTransferService asyncTransferService;

    @Test
    void getAccount_Success_Returns200AndTraceHeader() throws Exception {
        AccountResponse response = AccountResponse.builder()
                .accountNumber("1000000001")
                .accountType(AccountType.SAVINGS)
                .balance(new BigDecimal("5000.00"))
                .status(AccountStatus.ACTIVE)
                .build();

        when(accountService.getAccount("1000000001")).thenReturn(response);

        mockMvc.perform(get("/api/accounts/1000000001"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(jsonPath("$.accountNumber").value("1000000001"))
                .andExpect(jsonPath("$.balance").value(5000.00));
    }

    @Test
    void getAccount_NotFound_Returns404() throws Exception {
        when(accountService.getAccount("9999999999"))
                .thenThrow(new AccountNotFoundException("Account not found"));

        mockMvc.perform(get("/api/accounts/9999999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Account not found"));
    }

    @Test
    void withdraw_InsufficientBalance_Returns400() throws Exception {
        when(accountService.withdraw(any()))
                .thenThrow(new InsufficientBalanceException("Insufficient balance"));

        String body = """
                {
                  "accountNumber": "1000000001",
                  "amount": 90000.00
                }
                """;

        mockMvc.perform(post("/api/accounts/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Insufficient balance"));
    }

    @Test
    void transfer_Success_Returns200() throws Exception {
        TransferResponse response = TransferResponse.builder()
                .message("Transfer completed successfully.")
                .fromAccountNumber("1000000001")
                .toAccountNumber("1000000002")
                .amount(new BigDecimal("1000.00"))
                .build();

        when(accountService.transfer(eq("idem-123"), any())).thenReturn(response);

        String body = """
                {
                  "fromAccountNumber": "1000000001",
                  "toAccountNumber": "1000000002",
                  "amount": 1000.00
                }
                """;

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", "idem-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Transfer completed successfully."))
                .andExpect(jsonPath("$.amount").value(1000.00));
    }

    @Test
    void transfer_IdempotencyConflict_Returns409() throws Exception {
        when(accountService.transfer(eq("idem-dup"), any()))
                .thenThrow(new IdempotencyKeyReuseException("Idempotency key already used for a different request."));

        String body = """
                {
                  "fromAccountNumber": "1000000001",
                  "toAccountNumber": "1000000002",
                  "amount": 1500.00
                }
                """;

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", "idem-dup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }
}