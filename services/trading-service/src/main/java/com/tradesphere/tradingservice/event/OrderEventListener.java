package com.tradesphere.tradingservice.event;

import com.tradesphere.tradingservice.config.AsyncConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
public class OrderEventListener {

    @Async(AsyncConfig.TRADING_EVENT_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleOrderExecuted(OrderExecutedEvent event) {
        log.info(
                "[AUDIT/EVENT] Thread={} | Order executed successfully: orderId={}, userId={}, side={}, symbol={}, qty={}, price={}, commission={}, total={}",
                Thread.currentThread().getName(),
                event.orderId(),
                event.userId(),
                event.side(),
                event.symbol(),
                event.quantity(),
                event.price(),
                event.commissionFee(),
                event.totalAmount()
        );

        // Future extension points (isolated from core TradingService transaction):
        // 1. Persist audit trail records or update portfolio analytics metrics (use REQUIRES_NEW for DB writes)
        // 2. Dispatch best-effort user notifications (email / push / WebSocket)
        // 3. Trigger fast-path broker publishing (Kafka / RabbitMQ) backed by a Transactional Outbox
    }
}
