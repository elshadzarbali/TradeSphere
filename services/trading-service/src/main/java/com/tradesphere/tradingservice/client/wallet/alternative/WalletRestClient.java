package com.tradesphere.tradingservice.client.wallet.alternative;

import com.tradesphere.tradingservice.client.wallet.dto.WalletTransactionRequest;
import com.tradesphere.tradingservice.config.RestClientConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

// Alternative #1 to OpenFeign: Spring Framework 6.1+ fluent RestClient.
@Component
public class WalletRestClient {

    private final RestClient walletRestClient;

    public WalletRestClient(@Qualifier(RestClientConfig.WALLET_REST_CLIENT) RestClient walletRestClient) {
        this.walletRestClient = walletRestClient;
    }

    public void deposit(String userId, WalletTransactionRequest request) {
        walletRestClient.post()
                .uri("/api/v1/wallets/{userId}/deposit", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }

    public void withdraw(String userId, WalletTransactionRequest request) {
        walletRestClient.post()
                .uri("/api/v1/wallets/{userId}/withdraw", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }
}
