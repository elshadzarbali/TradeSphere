package com.tradesphere.tradingservice.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "trade_orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TradeOrder extends BaseEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private String userId;

    @Column(nullable = false, length = 20, updatable = false)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private OrderSide side;

    // For Crypto quantity (38, 18)
    @Column(nullable = false, precision = 38, scale = 18, updatable = false)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 38, scale = 18, updatable = false)
    private BigDecimal price;

    @Column(name = "commission_fee", nullable = false, precision = 38, scale = 18, updatable = false)
    private BigDecimal commissionFee;

    // For Crypto to Crypto buying or selling (38, 18)
    @Column(name = "total_amount", nullable = false, precision = 38, scale = 18, updatable = false)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    public enum OrderSide {
        BUY, SELL
    }

    public enum OrderStatus {
        PENDING, FILLED, REJECTED
    }
}
