package com.tradesphere.tradingservice.exception.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // Domain & Business Errors
    POSITION_NOT_FOUND("TRADING_001", "Position Not Found", HttpStatus.NOT_FOUND),
    INSUFFICIENT_SHARES("TRADING_002", "Insufficient Shares to Sell", HttpStatus.UNPROCESSABLE_ENTITY),
    WALLET_PAYMENT_FAILED("TRADING_003", "Wallet Payment Failed", HttpStatus.PAYMENT_REQUIRED),
    CONCURRENT_MODIFICATION("TRADING_004", "Concurrent Modification Conflict", HttpStatus.CONFLICT),
    ORDER_NOT_FOUND("TRADING_005", "Trade Order Not Found", HttpStatus.NOT_FOUND),

    // Request & Validation Errors
    INVALID_ARGUMENT("TRADING_400", "Invalid Argument", HttpStatus.BAD_REQUEST),
    MALFORMED_JSON("TRADING_401", "Malformed JSON Request", HttpStatus.BAD_REQUEST),
    VALIDATION_FAILED("TRADING_422", "Validation Failed", HttpStatus.BAD_REQUEST),

    // System Errors
    INTERNAL_ERROR("TRADING_500", "Internal Server Error", HttpStatus.INTERNAL_SERVER_ERROR),
    DOWNSTREAM_SERVICE_UNAVAILABLE("TRADING_503", "Downstream Service Unavailable", HttpStatus.SERVICE_UNAVAILABLE);

    private final String code;
    private final String title;
    private final HttpStatus httpStatus;
}
