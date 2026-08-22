package com.coinbootcamp.be.dto;

import java.math.BigDecimal;
import java.util.List;

public record PortfolioDto(
        BigDecimal krwBalance,
        List<HoldingDto> holdings
) {
}
