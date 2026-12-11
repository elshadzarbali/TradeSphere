package com.tradesphere.tradingservice.dto;

import com.tradesphere.tradingservice.domain.entity.TradeOrder;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

// userId will be read from header (X-User-Id) in future and it will be omitted in payload
public record PlaceOrderRequest(
        @NotBlank(message = "User ID is required")
        String userId,

        @NotBlank(message = "Symbol is required")
        @Size(max = 20, message = "Symbol cannot exceed 20 characters") // TODO: (Look) symbol.trim in this constructor or service layer
        @Pattern(
                regexp = "^\\s*[a-zA-Z0-9]+([.-][a-zA-Z0-9]+)*\\s*$",
                message = "Invalid symbol format. Use letters, numbers, and single dots or hyphens (e.g., NVDA, BRK.B, BTC-USD)!"
        )
        String symbol,

        @NotNull(message = "Order side is required")
        TradeOrder.OrderSide side,

        @NotNull(message = "Quantity is required")
        @Positive(message = "Quantity must be greater than zero")
        @Digits(integer = 20, fraction = 18, message = "Quantity exceeds allowed precision (20, 18)")
        BigDecimal quantity,

        @NotNull(message = "Price is required")
        @Positive(message = "Price must be greater than zero")
        @Digits(integer = 20, fraction = 18, message = "Price exceeds allowed precision (20, 18)")
        BigDecimal price
) {
}
