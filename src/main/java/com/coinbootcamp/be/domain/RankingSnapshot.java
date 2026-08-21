package com.coinbootcamp.be.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 랭킹 계산용 평가자산 스냅샷. 배치(예: 매일 자정)로 적재하고,
 * 현재 평가자산과 비교해 기간별(일/주/월) 수익률을 계산한다.
 */
@Entity
@Table(name = "ranking_snapshots")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RankingSnapshot {

    public enum Period { DAILY, WEEKLY, MONTHLY }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "period", nullable = false, length = 10)
    private Period period;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "asset_value", nullable = false, precision = 20, scale = 4)
    private BigDecimal assetValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public RankingSnapshot(Long userId, Period period, LocalDate periodStart, BigDecimal assetValue) {
        this.userId = userId;
        this.period = period;
        this.periodStart = periodStart;
        this.assetValue = assetValue;
    }
}
