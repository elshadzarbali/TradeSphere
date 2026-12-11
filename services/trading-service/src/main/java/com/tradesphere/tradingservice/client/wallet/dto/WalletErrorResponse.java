package com.tradesphere.tradingservice.client.wallet.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record WalletErrorResponse(
        Integer status,
        String errorCode,
        String title,
        String detail,
        String instance
) {
}
