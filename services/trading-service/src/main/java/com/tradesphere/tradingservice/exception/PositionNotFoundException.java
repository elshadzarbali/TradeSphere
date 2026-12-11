package com.tradesphere.tradingservice.exception;

import com.tradesphere.tradingservice.exception.model.ErrorCode;
import java.util.Map;

public class PositionNotFoundException extends BaseDomainException {

    public PositionNotFoundException(String userId, String symbol) {
        super(ErrorCode.POSITION_NOT_FOUND,
                String.format("Position not found for user %s and symbol %s", userId, symbol),
                Map.of("userId", userId, "symbol", symbol));
    }

}
