package com.coinbootcamp.be.service;

import com.coinbootcamp.be.dto.MarketInfo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 앱에서 다룰 종목 목록을 서버 기동 시 업비트 공개 API에서 한 번 받아와 들고 있는다.
 *
 * 왜 하드코딩하지 않는가:
 *  - 종목명(한글/영문)을 프론트에 중복으로 박아두면 상장/폐지 때마다 양쪽을 고쳐야 한다.
 *  - 업비트 원화마켓은 280종목이 넘는데, 전부 구독하면 틱이 그만큼 늘어나 홈서버가 감당하기 어렵다.
 *    그래서 24시간 거래대금 상위 N개만 골라서 쓴다 (app.upbit.market-count).
 *
 * 업비트 시세(Quotation) API는 인증이 필요 없어서 API 키 없이 호출한다.
 */
@Slf4j
@Component
public class MarketCatalog {

    private static final String MARKET_ALL_URL = "https://api.upbit.com/v1/market/all?isDetails=true";
    private static final String TICKER_URL = "https://api.upbit.com/v1/ticker?markets=";
    private static final int TICKER_CHUNK = 100;

    @Value("${app.upbit.market-count:30}")
    private int marketCount;

    /** 업비트 호출이 실패해도 앱은 떠야 하므로, 최소한의 대표 종목을 예비로 둔다. */
    @Value("${app.upbit.fallback-markets:KRW-BTC,KRW-ETH,KRW-XRP,KRW-SOL}")
    private String fallbackMarketsCsv;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private volatile List<MarketInfo> markets = List.of();

    @PostConstruct
    public void load() {
        try {
            markets = fetchTopMarkets();
            log.info("종목 카탈로그 로드 완료: {}개 - {}", markets.size(),
                    markets.stream().map(MarketInfo::code).collect(Collectors.joining(",")));
        } catch (Exception e) {
            markets = fallback();
            log.warn("업비트 종목 목록 조회 실패, 예비 목록으로 대체합니다 ({}개): {}", markets.size(), e.getMessage());
        }
    }

    public List<MarketInfo> all() {
        return markets;
    }

    public List<String> codes() {
        return markets.stream().map(MarketInfo::code).toList();
    }

    private List<MarketInfo> fetchTopMarkets() throws Exception {
        JsonNode all = getJson(MARKET_ALL_URL);

        // 원화마켓만, 그리고 거래유의 종목은 제외한다 (모의투자라도 굳이 보여줄 이유가 없다).
        List<MarketInfo> krw = new ArrayList<>();
        for (JsonNode m : all) {
            String code = m.path("market").asText("");
            if (!code.startsWith("KRW-")) continue;
            if (m.path("market_event").path("warning").asBoolean(false)) continue;
            krw.add(new MarketInfo(code, m.path("korean_name").asText(code), m.path("english_name").asText(code)));
        }
        if (krw.isEmpty()) throw new IllegalStateException("원화마켓 목록이 비어 있음");

        // 24시간 거래대금 기준 상위 N개만 고른다.
        var volumeByCode = new java.util.HashMap<String, Double>();
        List<String> codes = krw.stream().map(MarketInfo::code).toList();
        for (int i = 0; i < codes.size(); i += TICKER_CHUNK) {
            List<String> chunk = codes.subList(i, Math.min(i + TICKER_CHUNK, codes.size()));
            JsonNode tickers = getJson(TICKER_URL + String.join(",", chunk));
            for (JsonNode t : tickers) {
                volumeByCode.put(t.path("market").asText(), t.path("acc_trade_price_24h").asDouble(0));
            }
        }

        return krw.stream()
                .sorted(Comparator.comparingDouble((MarketInfo m) -> volumeByCode.getOrDefault(m.code(), 0.0)).reversed())
                .limit(Math.max(1, marketCount))
                .toList();
    }

    private JsonNode getJson(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) {
            throw new IllegalStateException("업비트 응답 " + res.statusCode() + " (" + url + ")");
        }
        return objectMapper.readTree(res.body());
    }

    private List<MarketInfo> fallback() {
        return java.util.Arrays.stream(fallbackMarketsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(code -> new MarketInfo(code, code.replace("KRW-", ""), code.replace("KRW-", "")))
                .toList();
    }
}
