package com.tradesphere.tradingservice.client.wallet.dto;

import java.math.BigDecimal;

public record WalletTransactionRequest(
        BigDecimal amount, // also in wallet-service
        String referenceId // also in wallet-service
) {

}
