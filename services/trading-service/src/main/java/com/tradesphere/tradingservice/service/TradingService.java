package com.tradesphere.tradingservice.service;

import com.tradesphere.tradingservice.client.wallet.WalletClient;
import com.tradesphere.tradingservice.client.wallet.dto.WalletTransactionRequest;
import com.tradesphere.tradingservice.domain.entity.Position;
import com.tradesphere.tradingservice.domain.entity.TradeOrder;
import com.tradesphere.tradingservice.domain.entity.TradeOrder.OrderStatus;
import com.tradesphere.tradingservice.dto.PlaceOrderRequest;
import com.tradesphere.tradingservice.dto.PositionResponse;
import com.tradesphere.tradingservice.dto.TradeOrderResponse;
import com.tradesphere.tradingservice.event.OrderExecutedEvent;
import com.tradesphere.tradingservice.exception.*;
import com.tradesphere.tradingservice.mapper.TradingMapper;
import com.tradesphere.tradingservice.repository.PositionRepository;
import com.tradesphere.tradingservice.repository.TradeOrderRepository;
import feign.FeignException;
import feign.RetryableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TradingService {

    private static final int FINANCIAL_SCALE = 18;
    private static final int MAX_REJECTION_REASON_LENGTH = 255;

    private enum CompensationAction {
        DEPOSIT, WITHDRAWAL
    }

    private final TradeOrderRepository tradeOrderRepository;
    private final PositionRepository positionRepository;
    private final WalletClient walletClient;
    private final TradingMapper tradingMapper;
    private final TransactionTemplate transactionTemplate;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${tradesphere.trading.commission-rate:0.001}")
    private BigDecimal commissionRate;

    public TradeOrderResponse placeOrder(PlaceOrderRequest request) {
        // TODO: Idempotency key should be added
        String normalizedSymbol = request.symbol().trim().toUpperCase();

        TradeOrder executedOrder = switch (request.side()) {
            case BUY -> executeBuyOrder(request, normalizedSymbol);
            case SELL -> executeSellOrder(request, normalizedSymbol);
        };

        return tradingMapper.toOrderResponse(executedOrder);
    }

    private TradeOrder executeBuyOrder(PlaceOrderRequest request, String symbol) {
        BigDecimal grossAmount = request.price()
                .multiply(request.quantity())
                .setScale(FINANCIAL_SCALE, RoundingMode.HALF_UP);
        BigDecimal commissionFee = grossAmount
                .multiply(commissionRate)
                .setScale(FINANCIAL_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalAmount = grossAmount.add(commissionFee);

        TradeOrder savedOrder = createPendingOrder(request, symbol, commissionFee, totalAmount);

        WalletTransactionRequest walletRequest = new WalletTransactionRequest(
                totalAmount, "TRADE-" + savedOrder.getId()
        );

        try {
            walletClient.withdraw(request.userId(), walletRequest);
        } catch (WalletPaymentFailedException | FeignException.FeignClientException ex) {
            // Definite failure (4xx business rejection) -> wallet-service rejected the operation without executing it
            markOrderRejected(savedOrder, ex.getMessage());
            throw ex;
        } catch (DownstreamServiceUnavailableException | RetryableException ex) {
            // Ambiguous failure (Read timed out / network drop, 5xx, 408) -> It is unknown whether the money has been deducted.
            // Order remains PENDING, OrderReconciliationJob (Sweeper) rejects or refunds with TRADE-{orderId}
            // by checking actual situation in wallet-service
            log.error(
                    "Ambiguous failure calling Wallet Service during BUY for order {}. Leaving order PENDING for reconciliation.",
                    savedOrder.getId(), ex
            );
            throw ex;
        } catch (Exception ex) {
            // Unexpected runtime error
            log.error(
                    "Unexpected error calling Wallet Service for order {}. Leaving PENDING for reconciliation.",
                    savedOrder.getId(), ex
            );
            throw ex;
        }

        try {
            return transactionTemplate.execute(status -> {
                Position position = positionRepository.findByUserIdAndSymbol(request.userId(), symbol)
                        .map(existing -> {
                            BigDecimal newAvgPrice = calculateWeightedAveragePrice(
                                    existing.getQuantity(),
                                    existing.getAverageBuyPrice(),
                                    request.quantity(),
                                    request.price()
                            );
                            existing.setAverageBuyPrice(newAvgPrice);
                            existing.setQuantity(existing.getQuantity().add(request.quantity()));
                            return existing;
                        })
                        .orElseGet(() -> Position.builder()
                                .userId(request.userId())
                                .symbol(symbol)
                                .quantity(request.quantity())
                                .averageBuyPrice(request.price())
                                .build());

                positionRepository.save(position);
                savedOrder.setStatus(OrderStatus.FILLED);
                TradeOrder filledOrder = tradeOrderRepository.save(savedOrder);

                log.info(
                        "[TRADING-TX] Thread={} | Publishing OrderExecutedEvent before COMMIT for orderId={}",
                        Thread.currentThread().getName(), filledOrder.getId()
                );
                eventPublisher.publishEvent(OrderExecutedEvent.from(filledOrder));
                return filledOrder;
            });
        } catch (Exception ex) {
            log.error("Settlement failed for BUY order {}. Initiating wallet refund.", savedOrder.getId(), ex);
            compensateWalletTransaction(savedOrder, CompensationAction.DEPOSIT);
            markOrderRejected(savedOrder, "Position settlement failed: " + ex.getMessage());
            throw ex;
        }
    }

    private TradeOrder executeSellOrder(PlaceOrderRequest request, String symbol) {
        // TODO Research: We dont put this calling to any transaction, what is the best practice?
        Position position = positionRepository.findByUserIdAndSymbol(request.userId(), symbol)
                .orElseThrow(() -> new PositionNotFoundException(request.userId(), symbol));

        if (position.getQuantity().compareTo(request.quantity()) < 0) {
            throw new InsufficientSharesException(position.getQuantity(), request.quantity());
        }

        BigDecimal grossAmount = request.price()
                .multiply(request.quantity())
                .setScale(FINANCIAL_SCALE, RoundingMode.HALF_UP);
        BigDecimal commissionFee = grossAmount
                .multiply(commissionRate)
                .setScale(FINANCIAL_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalAmount = grossAmount.subtract(commissionFee);

        // I case: price = 0.0000000001 and quantity = 0.000000001. grossAmount = 0.0000000000000000001 (It is about 0).
        // So commissionFee and totalAmount are 0.
        // II case: commissionRate comes from trading-service.yml. If someone mistakenly write commissionRate
        // 1 instead of 0.01 (for 1% commissionRate), totalAmount will be 0 or negative.
        if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Net sell amount after commission must be greater than zero");
        }

        TradeOrder savedOrder = createPendingOrder(request, symbol, commissionFee, totalAmount);

        WalletTransactionRequest walletRequest = new WalletTransactionRequest(
                totalAmount, "TRADE-" + savedOrder.getId()
        );

        try {
            walletClient.deposit(request.userId(), walletRequest);
        } catch (WalletPaymentFailedException | FeignException.FeignClientException ex) {
            // Definite Failure (4xx): Deposit rejected
            markOrderRejected(savedOrder, ex.getMessage());
            throw ex;
        } catch (DownstreamServiceUnavailableException | RetryableException ex) {
            // Ambiguous Failure (Read timed out, 5xx, 408): It is unknown whether the deposit has been successfully processed.
            // The order is not REJECTED — it remains PENDING so that the Reconciliation Job can verify it.
            log.error("Ambiguous failure calling Wallet Service during SELL for order {}. Leaving order PENDING for reconciliation.",
                    savedOrder.getId(), ex);
            throw ex;
        } catch (Exception ex) {
            // Unexpected runtime error
            log.error(
                    "Unexpected error calling Wallet Service for order {}. Leaving PENDING for reconciliation.",
                    savedOrder.getId(), ex
            );
            throw ex;
        }

        try {
            return transactionTemplate.execute(status -> {
                BigDecimal remainingQuantity = position.getQuantity().subtract(request.quantity());
                position.setQuantity(remainingQuantity);

                if (remainingQuantity.compareTo(BigDecimal.ZERO) == 0) {
                    position.setAverageBuyPrice(BigDecimal.ZERO);
                }

                positionRepository.save(position);
                savedOrder.setStatus(OrderStatus.FILLED);
                TradeOrder filledOrder = tradeOrderRepository.save(savedOrder);

                log.info(
                        "[TRADING-TX] Thread={} | Publishing OrderExecutedEvent before COMMIT for orderId={}",
                        Thread.currentThread().getName(), filledOrder.getId()
                );
                eventPublisher.publishEvent(OrderExecutedEvent.from(filledOrder));
                return filledOrder;
            });
        } catch (Exception ex) {
            log.error("Settlement failed for SELL order {}. Initiating wallet reversal.", savedOrder.getId(), ex);
            compensateWalletTransaction(savedOrder, CompensationAction.WITHDRAWAL);
            markOrderRejected(savedOrder, "Position settlement failed: " + ex.getMessage());
            throw ex;
        }
    }

    private TradeOrder createPendingOrder(PlaceOrderRequest request, String symbol,
                                          BigDecimal commissionFee, BigDecimal totalAmount) {
        TradeOrder order = TradeOrder.builder()
                .userId(request.userId())
                .symbol(symbol)
                .side(request.side())
                .quantity(request.quantity())
                .price(request.price())
                .commissionFee(commissionFee)
                .totalAmount(totalAmount)
                .status(OrderStatus.PENDING)
                .build();

        return transactionTemplate.execute(status -> tradeOrderRepository.save(order));
    }

    private BigDecimal calculateWeightedAveragePrice(
            BigDecimal oldQty, BigDecimal oldAvgPrice,
            BigDecimal buyQty, BigDecimal buyPrice) {

        if (oldQty.compareTo(BigDecimal.ZERO) == 0) return buyPrice;

        BigDecimal oldTotal = oldQty.multiply(oldAvgPrice);
        BigDecimal buyTotal = buyQty.multiply(buyPrice);
        BigDecimal newQty = oldQty.add(buyQty);

        return oldTotal.add(buyTotal).divide(newQty, FINANCIAL_SCALE, RoundingMode.HALF_UP);
    }

    private void compensateWalletTransaction(TradeOrder order, CompensationAction action) {
        WalletTransactionRequest refundRequest = new WalletTransactionRequest(
                order.getTotalAmount(), "REFUND-" + order.getId()
        );

        try {
            switch (action) {
                case DEPOSIT -> walletClient.deposit(order.getUserId(), refundRequest);
                case WITHDRAWAL -> walletClient.withdraw(order.getUserId(), refundRequest);
            }
            log.info("Compensation ({}) succeeded for order {}", action, order.getId());
        } catch (Exception compEx) {
            // TODO: add suppressed exception
            log.error("CRITICAL: Compensation ({}) FAILED for order {} (userId={}, amount={}). Manual intervention required!",
                    action, order.getId(), order.getUserId(), order.getTotalAmount(), compEx);
        }
    }

    private void markOrderRejected(TradeOrder order, String reason) {
        try {
            order.setStatus(OrderStatus.REJECTED);
            order.setRejectionReason(truncateReason(reason)); // TODO: test this case, especially reason size
            transactionTemplate.executeWithoutResult(status -> tradeOrderRepository.save(order));
        } catch (Exception dbEx) {
            // TODO: What can i do in here
            log.error("Failed to mark order {} as REJECTED in database", order.getId(), dbEx);
        }
    }

    private String truncateReason(String reason) {
        if (reason == null || reason.isBlank()) return "Unknown error";
        return reason.length() > MAX_REJECTION_REASON_LENGTH
                ? reason.substring(0, MAX_REJECTION_REASON_LENGTH)
                : reason;
    }

    @Transactional(readOnly = true)
    public TradeOrderResponse getOrderById(UUID orderId) {
        TradeOrder order = tradeOrderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        return tradingMapper.toOrderResponse(order);
    }

    @Transactional(readOnly = true)
    public List<TradeOrderResponse> getUserOrders(String userId) {
        return tradingMapper.toOrderResponseList(
                tradeOrderRepository.findByUserIdOrderByCreatedAtDesc(userId)
        );
    }

    @Transactional(readOnly = true)
    public List<PositionResponse> getUserPositions(String userId, boolean activeOnly) {
        List<Position> positions = activeOnly
                ? positionRepository.findByUserIdAndQuantityGreaterThan(userId, BigDecimal.ZERO)
                : positionRepository.findByUserId(userId);
        return tradingMapper.toPositionResponseList(positions);
    }

    @Transactional(readOnly = true)
    public PositionResponse getUserPositionBySymbol(String userId, String symbol) {
        String normalizedSymbol = symbol.trim().toUpperCase();
        Position position = positionRepository.findByUserIdAndSymbol(userId, normalizedSymbol)
                .orElseThrow(() -> new PositionNotFoundException(userId, normalizedSymbol));
        return tradingMapper.toPositionResponse(position);
    }
}
