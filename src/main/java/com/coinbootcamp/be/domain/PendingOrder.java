package com.coinbootcamp.be.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 예약(지정가) 매수/매도 주문. 서버가 매 틱마다 조건 충족 여부를 검사해 자동 체결한다.
 */
@Entity
@Table(name = "pending_orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PendingOrder {

    public enum Side { BUY, SELL }
    public enum Status { PENDING, EXECUTED, CANCELED }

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

    @Column(name = "target_price", nullable = false, precision = 20, scale = 4)
    private BigDecimal targetPrice;

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private Status status = Status.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    public PendingOrder(Long userId, String market, Side side, BigDecimal targetPrice, BigDecimal quantity) {
        this.userId = userId;
        this.market = market;
        this.side = side;
        this.targetPrice = targetPrice;
        this.quantity = quantity;
    }

    /** 현재가 기준으로 체결 조건을 충족하는지 확인한다. */
    public boolean isTriggered(BigDecimal currentPrice) {
        if (status != Status.PENDING) return false;
        return side == Side.BUY
                ? currentPrice.compareTo(targetPrice) <= 0
                : currentPrice.compareTo(targetPrice) >= 0;
    }

    public void markExecuted() {
        this.status = Status.EXECUTED;
        this.executedAt = LocalDateTime.now();
    }

    public void cancel() {
        if (status != Status.PENDING) {
            throw new IllegalStateException("대기 중인 주문만 취소할 수 있어요");
        }
        this.status = Status.CANCELED;
    }
}
