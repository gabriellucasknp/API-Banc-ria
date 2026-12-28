package com.gabrielsoares.banking.transaction.client;

import com.gabrielsoares.banking.common.exception.BankingException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Component
public class AccountServiceClient {

    private final RestClient restClient;

    public AccountServiceClient(
            @Value("${services.account.url:http://localhost:8082}") String accountServiceUrl,
            @Value("${security.internal.api-key}") String internalApiKey
    ) {
        this.restClient = RestClient.builder()
                .baseUrl(accountServiceUrl)
                .defaultHeader("X-Internal-Key", internalApiKey)
                .build();
    }

    public AccountSummary getAccount(UUID accountId) {
        try {
            return restClient.get()
                    .uri("/api/v1/internal/accounts/{id}", accountId)
                    .retrieve()
                    .body(AccountSummary.class);
        } catch (RestClientResponseException ex) {
            throw translateException(ex);
        }
    }

    public AccountSummary credit(UUID accountId, BigDecimal amount) {
        try {
            return restClient.post()
                    .uri("/api/v1/internal/accounts/{id}/credit", accountId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", amount))
                    .retrieve()
                    .body(AccountSummary.class);
        } catch (RestClientResponseException ex) {
            throw translateException(ex);
        }
    }

    public AccountSummary debit(UUID accountId, BigDecimal amount) {
        try {
            return restClient.post()
                    .uri("/api/v1/internal/accounts/{id}/debit", accountId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", amount))
                    .retrieve()
                    .body(AccountSummary.class);
        } catch (RestClientResponseException ex) {
            throw translateException(ex);
        }
    }

    public void transfer(UUID sourceAccountId, UUID destinationAccountId, BigDecimal amount) {
        try {
            restClient.post()
                    .uri("/api/v1/internal/accounts/transfer")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "sourceAccountId", sourceAccountId,
                            "destinationAccountId", destinationAccountId,
                            "amount", amount
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw translateException(ex);
        }
    }

    private BankingException translateException(RestClientResponseException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.BAD_GATEWAY;
        }
        return new BankingException("Erro no serviço de contas: " + ex.getResponseBodyAsString(), status, "ACCOUNT_SERVICE_ERROR");
    }
}
