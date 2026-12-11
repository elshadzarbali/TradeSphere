package com.tradesphere.tradingservice.exception.model;

public record ValidationError(
        String field,
        Object rejectedValue,
        String message
) {}
