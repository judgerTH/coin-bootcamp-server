package com.coinbootcamp.be.service;

import com.coinbootcamp.be.dto.PriceTick;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 마켓별 최신 시세를 메모리에 들고 있는 캐시.
 * 업비트 WS 클라이언트가 갱신하고, REST 스냅샷 조회 / 예약주문 체결 검사가 이걸 읽는다.
 */
@Component
public class PriceCache {

    private final Map<String, PriceTick> latest = new ConcurrentHashMap<>();

    public void update(PriceTick tick) {
        latest.put(tick.market(), tick);
    }

    public PriceTick get(String market) {
        return latest.get(market);
    }

    public Map<String, PriceTick> snapshot() {
        return Map.copyOf(latest);
    }
}
