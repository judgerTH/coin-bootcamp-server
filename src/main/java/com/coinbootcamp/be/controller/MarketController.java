package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.dto.PriceTick;
import com.coinbootcamp.be.service.PriceCache;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/markets")
@RequiredArgsConstructor
public class MarketController {

    private final PriceCache priceCache;

    /** 화면 최초 진입 시 스냅샷 조회용. 이후 실시간 갱신은 /ws/prices 구독으로 받는다. */
    @GetMapping("/ticker")
    public Map<String, PriceTick> ticker() {
        return priceCache.snapshot();
    }
}
