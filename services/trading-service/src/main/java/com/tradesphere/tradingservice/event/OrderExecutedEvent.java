package com.tradesphere.tradingservice.event;

import com.tradesphere.tradingservice.domain.entity.TradeOrder;
import com.tradesphere.tradingservice.domain.entity.TradeOrder.OrderSide;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderExecutedEvent(
        UUID orderId,
        String userId,
        String symbol,
        OrderSide side,
        BigDecimal quantity,
        BigDecimal price,
        BigDecimal commissionFee,
        BigDecimal totalAmount,
        Instant executedAt
){
    public static OrderExecutedEvent from(TradeOrder order){
        return new OrderExecutedEvent(
                order.getId(),
                order.getUserId(),
                order.getSymbol(),
                order.getSide(),
                order.getQuantity(),
                order.getPrice(),
                order.getCommissionFee(),
                order.getTotalAmount(),
                Instant.now()
        );
    }
}
