package com.tradesphere.tradingservice.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PositionResponse(
        UUID id,
        String userId,
        String symbol,
        BigDecimal quantity,
        BigDecimal averageBuyPrice,
        BigDecimal totalInvestedAmount,
        Instant updatedAt
) {}
