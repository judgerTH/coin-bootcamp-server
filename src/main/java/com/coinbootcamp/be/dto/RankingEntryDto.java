package com.coinbootcamp.be.dto;

import java.math.BigDecimal;

public record RankingEntryDto(
        int rank,
        Long userId,
        String displayName,
        BigDecimal totalAssets,
        BigDecimal pnl,
        BigDecimal pnlRate
) {
}
