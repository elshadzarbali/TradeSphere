package com.tradesphere.tradingservice.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tradesphere.tradingservice.domain.entity.TradeOrder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TradeOrderResponse(
        UUID id,
        String userId,
        String symbol,
        TradeOrder.OrderSide side,
        BigDecimal quantity,
        BigDecimal price,
        BigDecimal commissionFee,
        BigDecimal totalAmount,
        TradeOrder.OrderStatus status,
        String rejectionReason,
        Instant createdAt,
        Instant updatedAt
) {
}
