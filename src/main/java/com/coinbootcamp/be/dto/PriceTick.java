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
        /** 24시간 누적 거래대금(원화 환산). 홈 화면 "거래대금순" 정렬용 - 빗썸/업비트와 같은 기준. */
        BigDecimal accTradePrice24h
) {
}
