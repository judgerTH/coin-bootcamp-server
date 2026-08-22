package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.auth.AuthenticatedUser;
import com.coinbootcamp.be.auth.CurrentUser;
import com.coinbootcamp.be.dto.HoldingDto;
import com.coinbootcamp.be.dto.PortfolioDto;
import com.coinbootcamp.be.repository.HoldingRepository;
import com.coinbootcamp.be.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/portfolio")
@RequiredArgsConstructor
public class PortfolioController {

    private final WalletRepository walletRepository;
    private final HoldingRepository holdingRepository;

    @GetMapping
    public ResponseEntity<PortfolioDto> myPortfolio(@CurrentUser AuthenticatedUser user) {
        var wallet = walletRepository.findById(user.id())
                .orElseThrow(() -> new IllegalStateException("지갑을 찾을 수 없어요"));
        // 완전히 청산한(수량 0) 코인은 "보유 코인" 목록에 안 보이게 뺀다 - 거래내역(TradeRepository)엔
        // 그대로 남아있으니 히스토리가 없어지는 건 아니다.
        List<HoldingDto> holdings = holdingRepository.findAllByUserId(user.id()).stream()
                .filter(h -> h.getQuantity().signum() > 0)
                .map(HoldingDto::from)
                .toList();
        return ResponseEntity.ok(new PortfolioDto(wallet.getKrwBalance(), holdings));
    }
}
