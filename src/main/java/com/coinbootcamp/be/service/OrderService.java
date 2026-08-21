package com.coinbootcamp.be.service;

import com.coinbootcamp.be.domain.*;
import com.coinbootcamp.be.dto.PriceTick;
import com.coinbootcamp.be.repository.HoldingRepository;
import com.coinbootcamp.be.repository.PendingOrderRepository;
import com.coinbootcamp.be.repository.TradeRepository;
import com.coinbootcamp.be.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 매수/매도(시장가) 및 예약주문(지정가) 체결을 담당한다.
 *
 * 동시성 원칙: 같은 유저의 지갑(Wallet)·보유코인(Holding) row에 대해 항상
 * PESSIMISTIC_WRITE 락을 잡은 뒤 갱신한다. 시장가 주문은 HTTP 요청 스레드에서,
 * 예약주문 체결은 시세 틱 처리 스레드(UpbitPriceClient)에서 들어오므로
 * 같은 유저 데이터에 대한 동시 접근은 DB 락으로 직렬화한다.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private final WalletRepository walletRepository;
    private final HoldingRepository holdingRepository;
    private final TradeRepository tradeRepository;
    private final PendingOrderRepository pendingOrderRepository;

    /** 시장가 즉시 매수/매도 (REST API에서 호출). */
    @Transactional
    public Trade executeMarketOrder(Long userId, String market, Trade.Side side, BigDecimal quantity, BigDecimal currentPrice) {
        return settle(userId, market, side, quantity, currentPrice, Trade.Source.MARKET);
    }

    /** 예약(지정가) 주문 등록. 실제 체결은 checkAndExecutePendingOrders에서 틱마다 검사된다. */
    @Transactional
    public PendingOrder registerLimitOrder(Long userId, String market, PendingOrder.Side side, BigDecimal targetPrice, BigDecimal quantity) {
        PendingOrder order = new PendingOrder(userId, market, side, targetPrice, quantity);
        return pendingOrderRepository.save(order);
    }

    /** 시세 틱마다 호출: 해당 마켓의 대기 중인 예약주문 중 조건 충족한 것을 체결한다. */
    @Transactional
    public void checkAndExecutePendingOrders(PriceTick tick) {
        List<PendingOrder> candidates = pendingOrderRepository.findAllByMarketAndStatus(tick.market(), PendingOrder.Status.PENDING);
        for (PendingOrder order : candidates) {
            if (!order.isTriggered(tick.tradePrice())) continue;
            Trade.Side side = order.getSide() == PendingOrder.Side.BUY ? Trade.Side.BUY : Trade.Side.SELL;
            try {
                settle(order.getUserId(), order.getMarket(), side, order.getQuantity(), tick.tradePrice(), Trade.Source.LIMIT);
                order.markExecuted();
            } catch (IllegalStateException e) {
                // 잔고/보유수량 부족 등으로 체결 실패 시, 이번 틱에서는 건너뛰고 다음 기회에 재시도.
                // TODO: 반복 실패 시 자동 취소 정책 추가
            }
        }
    }

    private Trade settle(Long userId, String market, Trade.Side side, BigDecimal quantity, BigDecimal price, Trade.Source source) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("지갑을 찾을 수 없어요"));
        Holding holding = holdingRepository.findByUserIdAndMarket(userId, market)
                .orElseGet(() -> holdingRepository.save(new Holding(userId, market)));

        BigDecimal amount = price.multiply(quantity);

        if (side == Trade.Side.BUY) {
            wallet.deduct(amount);
            holding.applyBuy(quantity, price);
        } else {
            holding.applySell(quantity);
            wallet.add(amount);
        }

        return tradeRepository.save(new Trade(userId, market, side, quantity, price, source));
    }
}
