package com.gabrielsoares.banking.transaction;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gabrielsoares.banking.common.security.JwtTokenProvider;
import com.gabrielsoares.banking.transaction.client.AccountServiceClient;
import com.gabrielsoares.banking.transaction.client.AccountSummary;
import com.gabrielsoares.banking.transaction.dto.DepositWithdrawalRequest;
import com.gabrielsoares.banking.transaction.dto.TransferRequest;
import com.gabrielsoares.banking.transaction.messaging.TransactionEventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransactionServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private AccountServiceClient accountServiceClient;

    @MockitoBean
    private TransactionEventPublisher eventPublisher;

    @Test
    void shouldDepositWithIdempotencyAndRetrieveStatement() throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID destAccountId = UUID.randomUUID();
        String token = jwtTokenProvider.generateAccessToken(UUID.randomUUID(), customerId, "tx@bank.com", "CUSTOMER");

        AccountSummary sourceAcc = new AccountSummary(accountId, customerId, "0001", "12345678-9", "CHECKING", "ACTIVE", BigDecimal.ZERO);
        AccountSummary destAcc = new AccountSummary(destAccountId, UUID.randomUUID(), "0001", "87654321-0", "SAVINGS", "ACTIVE", BigDecimal.ZERO);

        when(accountServiceClient.getAccount(accountId)).thenReturn(sourceAcc);
        when(accountServiceClient.getAccount(destAccountId)).thenReturn(destAcc);
        when(accountServiceClient.credit(accountId, new BigDecimal("250.00"))).thenReturn(sourceAcc);

        DepositWithdrawalRequest dep = new DepositWithdrawalRequest(accountId, new BigDecimal("250.00"), "Depósito inicial");

        MvcResult first = mockMvc.perform(post("/api/v1/transactions/deposits")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", "dep-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dep)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("DEPOSIT"))
                .andExpect(jsonPath("$.amount").value(250.00))
                .andReturn();

        // Retry with same Idempotency-Key should return the exact same transaction without crediting twice
        MvcResult second = mockMvc.perform(post("/api/v1/transactions/deposits")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", "dep-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dep)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode firstJson = objectMapper.readTree(first.getResponse().getContentAsString());
        JsonNode secondJson = objectMapper.readTree(second.getResponse().getContentAsString());
        assertThat(firstJson.get("id").asText()).isEqualTo(secondJson.get("id").asText());
        verify(accountServiceClient, times(1)).credit(accountId, new BigDecimal("250.00"));

        // Transfer
        TransferRequest transfer = new TransferRequest(accountId, destAccountId, new BigDecimal("100.00"), "PIX aluguel");
        mockMvc.perform(post("/api/v1/transactions/transfers")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", "trf-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transfer)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("TRANSFER_OUT"));

        verify(eventPublisher, times(2)).publish(any());

        // Statement
        mockMvc.perform(get("/api/v1/transactions/statement/" + accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }
}
