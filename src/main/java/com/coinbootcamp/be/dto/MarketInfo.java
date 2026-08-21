package com.coinbootcamp.be.dto;

/**
 * 앱에서 다루는 종목 하나. 업비트 공개 API(/v1/market/all)에서 받아온 값 그대로 쓴다.
 *
 * @param code        업비트 마켓 코드 (예: KRW-BTC)
 * @param koreanName  한글 종목명 (예: 비트코인)
 * @param englishName 영문 종목명 (예: Bitcoin)
 */
public record MarketInfo(String code, String koreanName, String englishName) {

    /** KRW-BTC -> BTC. 프론트에서 심볼 뱃지로 쓴다. */
    public String symbol() {
        int idx = code.indexOf('-');
        return idx >= 0 ? code.substring(idx + 1) : code;
    }
}
