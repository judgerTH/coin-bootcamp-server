package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.dto.MarketInfo;
import com.coinbootcamp.be.dto.PriceTick;
import com.coinbootcamp.be.service.MarketCatalog;
import com.coinbootcamp.be.service.PriceCache;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/markets")
@RequiredArgsConstructor
public class MarketController {

    private final PriceCache priceCache;
    private final MarketCatalog marketCatalog;

    /**
     * 앱이 다루는 종목 목록(코드 + 한글/영문 이름). 프론트가 종목명을 하드코딩하지 않도록
     * 서버가 업비트에서 받아온 목록을 그대로 내려준다.
     */
    @GetMapping
    public List<MarketInfo> markets() {
        return marketCatalog.all();
    }

    /** 화면 최초 진입 시 스냅샷 조회용. 이후 실시간 갱신은 /ws/prices 구독으로 받는다. */
    @GetMapping("/ticker")
    public Map<String, PriceTick> ticker() {
        return priceCache.snapshot();
    }
}
