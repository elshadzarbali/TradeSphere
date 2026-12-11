package com.tradesphere.tradingservice.exception;

import com.tradesphere.tradingservice.exception.model.ErrorCode;
import java.util.Map;

public class WalletPaymentFailedException extends BaseDomainException {

    public WalletPaymentFailedException(String reason, Map<String, Object> upstreamMetadata) {
        super(ErrorCode.WALLET_PAYMENT_FAILED, "Wallet transaction failed: " + reason, upstreamMetadata);
    }
}
