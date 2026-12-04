package com.banking.banking_transaction_system.controller;

import com.banking.banking_transaction_system.dto.response.*;
import com.banking.banking_transaction_system.enums.TransactionStatus;
import com.banking.banking_transaction_system.enums.TransactionType;
import com.banking.banking_transaction_system.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/summary")
    public ResponseEntity<SystemSummaryReport> getSystemSummary() {
        return ResponseEntity.ok(reportService.getSystemSummary());
    }

    @GetMapping("/daily-transactions")
    public ResponseEntity<List<DailyTransactionReport>> getDailyTransactions(
            @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(reportService.getDailyTransactionReport(days));
    }

    @GetMapping("/breakdown")
    public ResponseEntity<List<TransactionBreakdownReport>> getTransactionBreakdown() {
        return ResponseEntity.ok(reportService.getTransactionBreakdown());
    }

    @GetMapping("/top-accounts")
    public ResponseEntity<List<TopAccountReport>> getTopAccounts(
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(reportService.getTopAccounts(limit));
    }

    @GetMapping("/transactions")
    public ResponseEntity<PagedResponse<TransactionResponse>> searchTransactions(
            @RequestParam(required = false) String accountNumber,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(
                reportService.searchTransactions(accountNumber, type, status, from, to, page, size));
    }
}
