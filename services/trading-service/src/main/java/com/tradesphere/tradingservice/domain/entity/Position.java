package com.tradesphere.tradingservice.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
        name = "positions",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_symbol", columnNames = {"user_id", "symbol"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Position extends BaseEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private String userId;

    @Column(nullable = false, length = 20, updatable = false)
    private String symbol;

    @Column(nullable = false, precision = 38, scale = 18)
    private BigDecimal quantity;

    @Column(name = "average_buy_price", nullable = false, precision = 38, scale = 18)
    private BigDecimal averageBuyPrice;
}
