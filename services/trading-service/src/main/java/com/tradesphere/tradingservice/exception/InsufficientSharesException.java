package com.tradesphere.tradingservice.exception;

import com.tradesphere.tradingservice.exception.model.ErrorCode;
import java.math.BigDecimal;
import java.util.Map;

public class InsufficientSharesException extends BaseDomainException {

    public InsufficientSharesException(BigDecimal currentQuantity, BigDecimal requestedQuantity) {
        super(ErrorCode.INSUFFICIENT_SHARES,
                "Not enough shares to complete the sell order.",
                Map.of("currentQuantity", currentQuantity, "requestedQuantity", requestedQuantity));
    }
}
