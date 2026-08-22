package com.coinbootcamp.be.dto;

import java.math.BigDecimal;

/** 업비트 ticker 메시지 중 우리가 쓰는 필드만 뽑은 내부 표준 모델. */
public record PriceTick(
        String market,
        BigDecimal tradePrice,
        BigDecimal openPrice,
        BigDecimal signedChangeRate,
        String change, // RISE | FALL | EVEN
        long timestamp,
        /** 24시간 누적 거래량(코인 개수, 거래대금 아님). 홈 화면 "거래량순" 정렬용. */
        BigDecimal accTradeVolume24h
) {
}
