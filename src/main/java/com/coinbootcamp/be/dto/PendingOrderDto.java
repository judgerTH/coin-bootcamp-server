package com.coinbootcamp.be.dto;

import com.coinbootcamp.be.domain.PendingOrder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PendingOrderDto(
        Long id,
        Long userId,
        String market,
        String side,
        BigDecimal targetPrice,
        BigDecimal quantity,
        String status,
        LocalDateTime createdAt,
        LocalDateTime executedAt
) {
    public static PendingOrderDto from(PendingOrder order) {
        return new PendingOrderDto(
                order.getId(),
                order.getUserId(),
                order.getMarket(),
                order.getSide().name(),
                order.getTargetPrice(),
                order.getQuantity(),
                order.getStatus().name(),
                order.getCreatedAt(),
                order.getExecutedAt()
        );
    }
}
