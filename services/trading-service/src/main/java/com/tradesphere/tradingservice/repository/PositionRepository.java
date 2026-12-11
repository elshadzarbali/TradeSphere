package com.tradesphere.tradingservice.repository;

import com.tradesphere.tradingservice.domain.entity.Position;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PositionRepository extends JpaRepository<Position, UUID> {
    Optional<Position> findByUserIdAndSymbol(String userId, String symbol);
    List<Position> findByUserId(String userId);
    List<Position> findByUserIdAndQuantityGreaterThan(String userId, BigDecimal quantity);
}
