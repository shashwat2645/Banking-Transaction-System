package com.banking.banking_transaction_system.controller;

import com.banking.banking_transaction_system.dto.response.PagedResponse;
import com.banking.banking_transaction_system.dto.response.SystemSummaryReport;
import com.banking.banking_transaction_system.dto.response.TransactionResponse;
import com.banking.banking_transaction_system.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReportController.class)
class ReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReportService reportService;

    @Test
    void getSystemSummary_Returns200() throws Exception {
        SystemSummaryReport summary = SystemSummaryReport.builder()
                .totalCustomers(5)
                .totalAccounts(8)
                .activeAccounts(7)
                .totalSystemBalance(new BigDecimal("100000.00"))
                .totalTransactions(50)
                .successfulTransactions(48)
                .failedTransactions(2)
                .totalSuccessfulVolume(new BigDecimal("45000.00"))
                .build();

        when(reportService.getSystemSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/reports/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCustomers").value(5))
                .andExpect(jsonPath("$.activeAccounts").value(7))
                .andExpect(jsonPath("$.totalSuccessfulVolume").value(45000.00));
    }

    @Test
    void searchTransactions_ReturnsPaged200() throws Exception {
        PagedResponse<TransactionResponse> paged = PagedResponse.<TransactionResponse>builder()
                .content(List.of())
                .page(0)
                .size(20)
                .totalElements(0)
                .totalPages(0)
                .last(true)
                .build();

        when(reportService.searchTransactions(
                any(), any(), any(), any(), any(), eq(0), eq(20)))
                .thenReturn(paged);

        mockMvc.perform(get("/api/reports/transactions")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.last").value(true));
    }
}
