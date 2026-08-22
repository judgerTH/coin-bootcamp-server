package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.dto.TradeDto;
import com.coinbootcamp.be.repository.TradeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<List<TradeDto>> myTrades(@RequestHeader("X-User-Id") Long userId) {
        List<TradeDto> trades = tradeRepository.findAllByUserIdOrderByExecutedAtDesc(userId).stream()
                .map(TradeDto::from)
                .toList();
        return ResponseEntity.ok(trades);
    }
}
