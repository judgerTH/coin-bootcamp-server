package com.coinbootcamp.be.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 보상형 광고 시청으로 게임머니를 충전한 기록. */
@Entity
@Table(name = "ad_reward_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdRewardLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "reward_type", nullable = false, length = 30)
    private String rewardType;

    @Column(name = "krw_granted", nullable = false, precision = 20, scale = 4)
    private BigDecimal krwGranted;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public AdRewardLog(Long userId, String rewardType, BigDecimal krwGranted) {
        this.userId = userId;
        this.rewardType = rewardType;
        this.krwGranted = krwGranted;
    }
}
