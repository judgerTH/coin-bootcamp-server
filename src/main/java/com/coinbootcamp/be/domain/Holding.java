package com.coinbootcamp.be.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * 유저가 보유한 코인 수량 및 평단가. (user_id, market) 복합키.
 */
@Entity
@Table(name = "holdings")
@IdClass(Holding.HoldingId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Holding {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Id
    @Column(name = "market", length = 20)
    private String market; // e.g. KRW-BTC

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity = BigDecimal.ZERO;

    @Column(name = "avg_price", nullable = false, precision = 20, scale = 4)
    private BigDecimal avgPrice = BigDecimal.ZERO;

    public Holding(Long userId, String market) {
        this.userId = userId;
        this.market = market;
    }

    public void applyBuy(BigDecimal buyQty, BigDecimal buyPrice) {
        BigDecimal totalCostBefore = this.avgPrice.multiply(this.quantity);
        BigDecimal newQty = this.quantity.add(buyQty);
        BigDecimal totalCostAfter = totalCostBefore.add(buyPrice.multiply(buyQty));
        this.avgPrice = newQty.signum() == 0 ? BigDecimal.ZERO : totalCostAfter.divide(newQty, 4, java.math.RoundingMode.HALF_UP);
        this.quantity = newQty;
    }

    public void applySell(BigDecimal sellQty) {
        if (this.quantity.compareTo(sellQty) < 0) {
            throw new IllegalStateException("보유 수량보다 많이 매도할 수 없어요");
        }
        this.quantity = this.quantity.subtract(sellQty);
        if (this.quantity.signum() == 0) {
            this.avgPrice = BigDecimal.ZERO;
        }
    }

    @Getter
    @NoArgsConstructor
    public static class HoldingId implements Serializable {
        private Long userId;
        private String market;

        public HoldingId(Long userId, String market) {
            this.userId = userId;
            this.market = market;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof HoldingId that)) return false;
            return Objects.equals(userId, that.userId) && Objects.equals(market, that.market);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, market);
        }
    }
}
