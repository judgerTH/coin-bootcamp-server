package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.repository.HoldingRepository;
import com.coinbootcamp.be.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/portfolio")
@RequiredArgsConstructor
public class PortfolioController {

    private final WalletRepository walletRepository;
    private final HoldingRepository holdingRepository;

    @GetMapping
    public Map<String, Object> myPortfolio(@RequestHeader("X-User-Id") Long userId) {
        var wallet = walletRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("지갑을 찾을 수 없어요"));
        List<com.coinbootcamp.be.domain.Holding> holdings = holdingRepository.findAllByUserId(userId);
        return Map.of(
                "krwBalance", wallet.getKrwBalance(),
                "holdings", holdings
        );
    }
}
