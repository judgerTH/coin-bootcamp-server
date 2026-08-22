package com.coinbootcamp.be.dto;

import com.coinbootcamp.be.domain.Holding;

import java.math.BigDecimal;

public record HoldingDto(
        Long userId,
        String market,
        BigDecimal quantity,
        BigDecimal avgPrice
) {
    public static HoldingDto from(Holding holding) {
        return new HoldingDto(holding.getUserId(), holding.getMarket(), holding.getQuantity(), holding.getAvgPrice());
    }
}
