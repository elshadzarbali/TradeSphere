package com.tradesphere.tradingservice.client.wallet;

import com.tradesphere.tradingservice.client.wallet.dto.WalletTransactionRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "wallet-service", path = "/api/v1/wallets", configuration = FeignConfig.class)
public interface WalletClient {

    @PostMapping("/{userId}/deposit")
    void deposit(@PathVariable("userId") String userId,
                 @RequestBody WalletTransactionRequest request);

    @PostMapping("/{userId}/withdraw")
    void withdraw(@PathVariable("userId") String userId,
                  @RequestBody WalletTransactionRequest request);
}
