package com.coinbootcamp.be.service;

import com.coinbootcamp.be.dto.Candle;
import com.coinbootcamp.be.exception.UpstreamServiceException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 업비트 캔들(분/일봉) 공개 API 프록시.
 *
 * 여러 유저가 동시에 앱을 켜도 같은 (market, unit/일봉, count) 조합이면 짧은 TTL 동안은
 * 캐시를 그대로 내려주고, 업비트에는 TTL당 최대 1번만 요청한다 — 업비트 레이트리밋 보호 목적.
 */
@Slf4j
@Component
public class UpbitCandleClient {

    private static final Set<Integer> ALLOWED_UNITS = Set.of(1, 3, 5, 15, 30, 60, 240);
    private static final String MINUTE_URL = "https://api.upbit.com/v1/candles/minutes/%d?market=%s&count=%d";
    private static final String DAY_URL = "https://api.upbit.com/v1/candles/days?market=%s&count=%d";

    @Value("${app.upbit.candle-cache-ttl-ms:2000}")
    private long cacheTtlMs;

    @Value("${app.upbit.candle-max-count:200}")
    private int maxCount;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final Map<CacheKey, CachedEntry> cache = new ConcurrentHashMap<>();

    public List<Candle> minuteCandles(String market, int unit, int count) {
        if (!ALLOWED_UNITS.contains(unit)) {
            throw new IllegalArgumentException("지원하지 않는 분봉 단위입니다: " + unit + " (허용값: " + ALLOWED_UNITS + ")");
        }
        int clampedCount = clampCount(count);
        String url = MINUTE_URL.formatted(unit, market, clampedCount);
        return fetchCached(new CacheKey(market, "m" + unit, clampedCount), url);
    }

    public List<Candle> dayCandles(String market, int count) {
        int clampedCount = clampCount(count);
        String url = DAY_URL.formatted(market, clampedCount);
        return fetchCached(new CacheKey(market, "day", clampedCount), url);
    }

    private int clampCount(int count) {
        return Math.max(1, Math.min(count, maxCount));
    }

    private List<Candle> fetchCached(CacheKey key, String url) {
        CachedEntry cached = cache.get(key);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.fetchedAt() < cacheTtlMs) {
            return cached.data();
        }

        List<Candle> fresh = fetchFromUpbit(url);
        cache.put(key, new CachedEntry(fresh, now));
        return fresh;
    }

    private List<Candle> fetchFromUpbit(String url) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) {
                throw new UpstreamServiceException("업비트 캔들 응답 " + res.statusCode() + " (" + url + ")", null);
            }

            JsonNode arr = objectMapper.readTree(res.body());
            List<Candle> candles = new ArrayList<>();
            for (JsonNode n : arr) {
                candles.add(parseCandle(n));
            }
            // 업비트는 최신 -> 과거 순으로 내려주므로, 차트 라이브러리가 요구하는 과거 -> 최신으로 뒤집는다.
            Collections.reverse(candles);
            return candles;
        } catch (UpstreamServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new UpstreamServiceException("업비트 캔들 조회 실패 (" + url + "): " + e.getMessage(), e);
        }
    }

    /**
     * candle_date_time_utc(캔들 시작 시각)를 UTC epoch ms로 파싱한다.
     * 업비트가 함께 내려주는 timestamp 필드(마지막 체결 시각)는 절대 쓰지 않는다 — 그걸 쓰면
     * 프론트가 실시간 틱을 병합할 때 계산하는 버킷 시작 시각과 어긋난다.
     */
    private Candle parseCandle(JsonNode n) {
        long ts = LocalDateTime.parse(n.path("candle_date_time_utc").asText())
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli();

        return new Candle(
                n.path("market").asText(),
                ts,
                new BigDecimal(n.path("opening_price").asText()),
                new BigDecimal(n.path("high_price").asText()),
                new BigDecimal(n.path("low_price").asText()),
                new BigDecimal(n.path("trade_price").asText()),
                new BigDecimal(n.path("candle_acc_trade_volume").asText())
        );
    }

    private record CacheKey(String market, String kind, int count) {
    }

    private record CachedEntry(List<Candle> data, long fetchedAt) {
    }
}
