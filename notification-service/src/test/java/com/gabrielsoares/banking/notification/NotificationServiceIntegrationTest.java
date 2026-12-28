package com.gabrielsoares.banking.notification;

import com.gabrielsoares.banking.common.event.TransactionEvent;
import com.gabrielsoares.banking.common.security.JwtTokenProvider;
import com.gabrielsoares.banking.notification.dto.NotificationResponse;
import com.gabrielsoares.banking.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void shouldRecordListAndMarkNotificationAsRead() throws Exception {
        UUID customerId = UUID.randomUUID();
        String token = jwtTokenProvider.generateAccessToken(UUID.randomUUID(), customerId, "notif@bank.com", "CUSTOMER");

        TransactionEvent event = new TransactionEvent(
                UUID.randomUUID(), customerId, UUID.randomUUID(), null,
                "DEPOSIT", new BigDecimal("150.00"), "Depósito via PIX", Instant.now()
        );
        NotificationResponse created = notificationService.recordFromTransaction(event);

        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].read").value(false));

        mockMvc.perform(patch("/api/v1/notifications/" + created.id() + "/read")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
    }
}
