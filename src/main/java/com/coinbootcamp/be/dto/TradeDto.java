package com.coinbootcamp.be.dto;

import com.coinbootcamp.be.domain.Trade;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TradeDto(
        Long id,
        Long userId,
        String market,
        String side,
        BigDecimal quantity,
        BigDecimal price,
        String source,
        LocalDateTime executedAt
) {
    public static TradeDto from(Trade trade) {
        return new TradeDto(
                trade.getId(),
                trade.getUserId(),
                trade.getMarket(),
                trade.getSide().name(),
                trade.getQuantity(),
                trade.getPrice(),
                trade.getSource().name(),
                trade.getExecutedAt()
        );
    }
}
