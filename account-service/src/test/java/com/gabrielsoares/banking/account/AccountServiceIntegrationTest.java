package com.gabrielsoares.banking.account;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gabrielsoares.banking.account.domain.enums.AccountType;
import com.gabrielsoares.banking.account.dto.BalanceAdjustmentRequest;
import com.gabrielsoares.banking.account.dto.CreateAccountRequest;
import com.gabrielsoares.banking.account.dto.InternalTransferRequest;
import com.gabrielsoares.banking.common.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void shouldCreateAccountsAndExecuteAtomicTransferWithInsufficientFundsRollback() throws Exception {
        UUID customer1 = UUID.randomUUID();
        UUID customer2 = UUID.randomUUID();
        String token1 = jwtTokenProvider.generateAccessToken(UUID.randomUUID(), customer1, "c1@bank.com", "CUSTOMER");
        String token2 = jwtTokenProvider.generateAccessToken(UUID.randomUUID(), customer2, "c2@bank.com", "CUSTOMER");

        MvcResult acc1Res = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAccountRequest(AccountType.CHECKING))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.balance").value(0.00))
                .andReturn();
        UUID acc1Id = UUID.fromString(objectMapper.readTree(acc1Res.getResponse().getContentAsString()).get("id").asText());

        MvcResult acc2Res = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + token2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAccountRequest(AccountType.SAVINGS))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID acc2Id = UUID.fromString(objectMapper.readTree(acc2Res.getResponse().getContentAsString()).get("id").asText());

        // Customer 1 cannot read Customer 2's account
        mockMvc.perform(get("/api/v1/accounts/" + acc2Id)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isForbidden());

        // Credit account 1 with 500.00 via internal endpoint
        mockMvc.perform(post("/api/v1/internal/accounts/" + acc1Id + "/credit")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BalanceAdjustmentRequest(new BigDecimal("500.00")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(500.00));

        // Transfer 200.00 from acc1 to acc2
        mockMvc.perform(post("/api/v1/internal/accounts/transfer")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalTransferRequest(acc1Id, acc2Id, new BigDecimal("200.00")))))
                .andExpect(status().isNoContent());

        // Attempt transfer exceeding balance (400.00 > 300.00) -> 422
        mockMvc.perform(post("/api/v1/internal/accounts/transfer")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalTransferRequest(acc1Id, acc2Id, new BigDecimal("400.00")))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_FUNDS"));

        // Verify final balances remain 300.00 and 200.00
        mockMvc.perform(get("/api/v1/accounts/" + acc1Id + "/balance")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(300.00));

        mockMvc.perform(get("/api/v1/accounts/" + acc2Id + "/balance")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(200.00));
    }
}
