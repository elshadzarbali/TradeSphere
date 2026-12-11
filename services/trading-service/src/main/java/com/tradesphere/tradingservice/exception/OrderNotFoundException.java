package com.tradesphere.tradingservice.exception;

import com.tradesphere.tradingservice.exception.model.ErrorCode;

import java.util.Map;
import java.util.UUID;

public class OrderNotFoundException extends BaseDomainException {

    public OrderNotFoundException(UUID orderId) {
        super(
                ErrorCode.ORDER_NOT_FOUND,
                String.format("Trade order not found with id: %s", orderId),
                Map.of("orderId", orderId.toString())
        );
    }
}
