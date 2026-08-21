package com.coinbootcamp.be.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 체결된 거래 기록. 게임머니 로직용 원장이자, 행동 로그(어떤 코인을 언제 얼마나 거래했는지)를 겸한다.
 */
@Entity
@Table(name = "trades")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Trade {

    public enum Side { BUY, SELL }
    public enum Source { MARKET, LIMIT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "market", nullable = false, length = 20)
    private String market;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", nullable = false, length = 10)
    private Side side;

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity;

    @Column(name = "price", nullable = false, precision = 20, scale = 4)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 10)
    private Source source;

    @Column(name = "executed_at", nullable = false)
    private LocalDateTime executedAt = LocalDateTime.now();

    public Trade(Long userId, String market, Side side, BigDecimal quantity, BigDecimal price, Source source) {
        this.userId = userId;
        this.market = market;
        this.side = side;
        this.quantity = quantity;
        this.price = price;
        this.source = source;
    }
}
