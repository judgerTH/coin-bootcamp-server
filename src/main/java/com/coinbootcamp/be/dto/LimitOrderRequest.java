package com.coinbootcamp.be.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record LimitOrderRequest(
        @NotBlank String market,
        @NotBlank String side, // BUY | SELL
        @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal targetPrice,
        @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal quantity
) {
}
