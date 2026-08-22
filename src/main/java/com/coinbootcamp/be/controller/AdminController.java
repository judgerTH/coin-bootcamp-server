package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.auth.AuthenticatedUser;
import com.coinbootcamp.be.auth.CurrentUser;
import com.coinbootcamp.be.exception.ForbiddenException;
import com.coinbootcamp.be.repository.HoldingRepository;
import com.coinbootcamp.be.repository.PendingOrderRepository;
import com.coinbootcamp.be.repository.TradeRepository;
import com.coinbootcamp.be.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * 테스트/데모 계정을 초기 상태로 되돌리는 관리자 전용 도구.
 *
 * 리셋 대상은 일반 API와 똑같이 X-User-Id 헤더(dev-key 규칙, HeaderUserIdentityResolver 참고)로
 * 지정한다 - "이 요청을 보낸 사람"이 아니라 "리셋할 대상"이라는 의미로 재사용하는 것.
 * X-Admin-Secret 헤더가 app.admin.secret과 일치해야만 동작하고, 그 값이 아예 비어있으면
 * (설정을 깜빡한 경우) 무조건 거부한다 - 빈 값끼리 매칭되는 사고를 막기 위해서.
 *
 * users row 자체는 지우지 않는다 - 계정을 삭제하는 게 아니라 게임 진행 상황(거래내역/보유코인/
 * 예약주문/지갑잔고)만 초기 상태로 되돌리는 용도라서.
 */
@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final TradeRepository tradeRepository;
    private final PendingOrderRepository pendingOrderRepository;
    private final HoldingRepository holdingRepository;
    private final WalletRepository walletRepository;

    @Value("${app.admin.secret:}")
    private String adminSecret;

    @Value("${app.wallet.initial-krw}")
    private BigDecimal initialKrw;

    @PostMapping("/reset")
    @Transactional
    public ResponseEntity<Void> reset(@CurrentUser AuthenticatedUser target,
                                       @RequestHeader("X-Admin-Secret") String providedSecret) {
        if (adminSecret.isBlank() || !adminSecret.equals(providedSecret)) {
            throw new ForbiddenException("관리자 시크릿이 올바르지 않아요");
        }

        Long userId = target.id();
        tradeRepository.deleteAllByUserId(userId);
        pendingOrderRepository.deleteAllByUserId(userId);
        holdingRepository.deleteAllByUserId(userId);
        walletRepository.findByUserId(userId).ifPresent(w -> w.reset(initialKrw));

        log.info("관리자 리셋 완료: userId={}", userId);
        return ResponseEntity.ok().build();
    }
}
