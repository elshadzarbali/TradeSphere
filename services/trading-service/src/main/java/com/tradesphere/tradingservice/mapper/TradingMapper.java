package com.tradesphere.tradingservice.mapper;

import com.tradesphere.tradingservice.domain.entity.Position;
import com.tradesphere.tradingservice.domain.entity.TradeOrder;
import com.tradesphere.tradingservice.dto.PositionResponse;
import com.tradesphere.tradingservice.dto.TradeOrderResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import java.util.List;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface TradingMapper {

    TradeOrderResponse toOrderResponse(TradeOrder order);

    List<TradeOrderResponse> toOrderResponseList(List<TradeOrder> orders);

    @Mapping(
            target = "totalInvestedAmount",
            expression = "java(position.getQuantity().multiply(position.getAverageBuyPrice()))"
    )
    PositionResponse toPositionResponse(Position position);

    List<PositionResponse> toPositionResponseList(List<Position> positions);
}
