package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.dto.Candle;
import com.coinbootcamp.be.dto.MarketInfo;
import com.coinbootcamp.be.dto.PriceTick;
import com.coinbootcamp.be.service.MarketCatalog;
import com.coinbootcamp.be.service.PriceCache;
import com.coinbootcamp.be.service.UpbitCandleClient;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/markets")
@RequiredArgsConstructor
public class MarketController {

    private final PriceCache priceCache;
    private final MarketCatalog marketCatalog;
    private final UpbitCandleClient upbitCandleClient;

    /**
     * 앱이 다루는 종목 목록(코드 + 한글/영문 이름). 프론트가 종목명을 하드코딩하지 않도록
     * 서버가 업비트에서 받아온 목록을 그대로 내려준다.
     */
    @GetMapping
    public ResponseEntity<List<MarketInfo>> markets() {
        return ResponseEntity.ok(marketCatalog.all());
    }

    /** 화면 최초 진입 시 스냅샷 조회용. 이후 실시간 갱신은 /ws/prices 구독으로 받는다. */
    @GetMapping("/ticker")
    public ResponseEntity<Map<String, PriceTick>> ticker() {
        return ResponseEntity.ok(priceCache.snapshot());
    }

    /** 차트 초기 로드/타임프레임 전환 시 과거 분봉 조회용. 실시간 갱신은 WS 틱을 프론트에서 병합한다. */
    @GetMapping("/{market}/candles")
    public ResponseEntity<List<Candle>> minuteCandles(
            @PathVariable String market,
            @RequestParam int unit,
            @RequestParam(defaultValue = "200") int count
    ) {
        return ResponseEntity.ok(upbitCandleClient.minuteCandles(market, unit, count));
    }

    /** 일봉 전용 엔드포인트. */
    @GetMapping("/{market}/candles/days")
    public ResponseEntity<List<Candle>> dayCandles(
            @PathVariable String market,
            @RequestParam(defaultValue = "200") int count
    ) {
        return ResponseEntity.ok(upbitCandleClient.dayCandles(market, count));
    }
}
