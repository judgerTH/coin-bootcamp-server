package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.domain.Trade;
import com.coinbootcamp.be.repository.TradeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/trades")
@RequiredArgsConstructor
public class TradeController {

    private final TradeRepository tradeRepository;

    @GetMapping
    public List<Trade> myTrades(@RequestHeader("X-User-Id") Long userId) {
        return tradeRepository.findAllByUserIdOrderByExecutedAtDesc(userId);
    }
}
