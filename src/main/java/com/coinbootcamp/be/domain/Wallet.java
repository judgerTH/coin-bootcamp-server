package com.coinbootcamp.be.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 유저의 게임머니(원화) 잔고. 실제 현금과 무관한 가상 잔고이며 충전은 보상형 광고 시청으로만 이루어진다.
 */
@Entity
@Table(name = "wallets")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Wallet {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "krw_balance", nullable = false, precision = 20, scale = 4)
    private BigDecimal krwBalance;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Wallet(User user, BigDecimal initialKrw) {
        this.user = user;
        this.krwBalance = initialKrw;
    }

    public void deduct(BigDecimal amount) {
        if (this.krwBalance.compareTo(amount) < 0) {
            throw new IllegalStateException("게임머니가 부족해요");
        }
        this.krwBalance = this.krwBalance.subtract(amount);
        this.updatedAt = LocalDateTime.now();
    }

    public void add(BigDecimal amount) {
        this.krwBalance = this.krwBalance.add(amount);
        this.updatedAt = LocalDateTime.now();
    }
}
