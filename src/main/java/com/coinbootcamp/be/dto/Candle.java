package com.coinbootcamp.be.dto;

import java.math.BigDecimal;

/**
 * 업비트 분/일봉 캔들 응답을 공통 포맷으로 정규화한 모델.
 *
 * @param timestamp 캔들 시작 시각(UTC epoch ms). 업비트 응답의 candle_date_time_utc를 파싱한 값이며,
 *                  업비트가 함께 내려주는 timestamp 필드(그 캔들의 마지막 체결 시각)와는 다르다 —
 *                  프론트에서 실시간 틱을 같은 버킷 시작 시각으로 병합해야 하므로 반드시 시작 시각을 써야 한다.
 */
public record Candle(
        String market,
        long timestamp,
        BigDecimal openingPrice,
        BigDecimal highPrice,
        BigDecimal lowPrice,
        BigDecimal tradePrice,
        BigDecimal candleAccTradeVolume
) {
}
