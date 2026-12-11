package com.tradesphere.tradingservice.client.wallet.alternative;

import com.tradesphere.tradingservice.client.wallet.dto.WalletTransactionRequest;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;


// Alternative #2 to OpenFeign: Spring 6 declarative HTTP interface.
@HttpExchange("/api/v1/wallets")
public interface WalletHttpExchangeClient {

    @PostExchange("/{userId}/deposit")
    void deposit(
            @PathVariable("userId") String userId,
            @RequestBody WalletTransactionRequest request
    );

    @PostExchange("/{userId}/withdraw")
    void withdraw(
            @PathVariable("userId") String userId,
            @RequestBody WalletTransactionRequest request
    );
}
