package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.auth.AuthenticatedUser;
import com.coinbootcamp.be.auth.CurrentUser;
import com.coinbootcamp.be.dto.TradeDto;
import com.coinbootcamp.be.repository.TradeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/trades")
@RequiredArgsConstructor
public class TradeController {

    private final TradeRepository tradeRepository;

    @GetMapping
    public ResponseEntity<List<TradeDto>> myTrades(@CurrentUser AuthenticatedUser user) {
        List<TradeDto> trades = tradeRepository.findAllByUserIdOrderByExecutedAtDesc(user.id()).stream()
                .map(TradeDto::from)
                .toList();
        return ResponseEntity.ok(trades);
    }
}
