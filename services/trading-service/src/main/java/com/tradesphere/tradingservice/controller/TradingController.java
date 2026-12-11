package com.tradesphere.tradingservice.controller;

import com.tradesphere.tradingservice.dto.PlaceOrderRequest;
import com.tradesphere.tradingservice.dto.PositionResponse;
import com.tradesphere.tradingservice.dto.TradeOrderResponse;
import com.tradesphere.tradingservice.service.TradingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trades")
@RequiredArgsConstructor
@Tag(name = "Trading", description = "Order execution and portfolio position management")
public class TradingController {

    private final TradingService tradingService;

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Place a BUY or SELL order")
    public TradeOrderResponse placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
        return tradingService.placeOrder(request);
    }

    @GetMapping("/orders/{orderId}")
    @Operation(summary = "Get trade order details by ID")
    public TradeOrderResponse getOrderById(@PathVariable UUID orderId) {
        return tradingService.getOrderById(orderId);
    }

    /**
     * Note: userId is intentionally typed as String (unlike internal UUID orderId)
     * to stay decoupled from external Identity Provider formats (e.g., Keycloak, OAuth2 'sub' claim, Auth0).
     */
    // TODO: use user-scoped path ('me' instead of userId) or method-level security
    // TODO: implement pageable
    @GetMapping("/users/{userId}/orders")
    @Operation(summary = "Get trade order history for a user")
    public List<TradeOrderResponse> getUserOrders(@PathVariable String userId) {
        return tradingService.getUserOrders(userId);
    }

    @GetMapping("/users/{userId}/positions")
    @Operation(summary = "Get portfolio positions for a user")
    public List<PositionResponse> getUserPositions(
            @PathVariable String userId,
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return tradingService.getUserPositions(userId, activeOnly);
    }

    @GetMapping("/users/{userId}/positions/{symbol}")
    @Operation(summary = "Get a specific symbol position for a user")
    public PositionResponse getUserPositionBySymbol(
            @PathVariable String userId,
            @PathVariable String symbol) {
        return tradingService.getUserPositionBySymbol(userId, symbol);
    }
}
