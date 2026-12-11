package com.tradesphere.tradingservice.repository;

import com.tradesphere.tradingservice.domain.entity.TradeOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TradeOrderRepository extends JpaRepository<TradeOrder, UUID> {
    List<TradeOrder> findByUserIdOrderByCreatedAtDesc(String userId);
}
