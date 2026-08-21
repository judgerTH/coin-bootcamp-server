package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.domain.PendingOrder;
import com.coinbootcamp.be.domain.Trade;
import com.coinbootcamp.be.dto.LimitOrderRequest;
import com.coinbootcamp.be.dto.MarketOrderRequest;
import com.coinbootcamp.be.repository.PendingOrderRepository;
import com.coinbootcamp.be.service.OrderService;
import com.coinbootcamp.be.service.PriceCache;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * TODO: 지금은 X-User-Id 헤더로 유저를 식별하는 임시 방식이에요.
 * 토스 로그인 연동 후에는 인증 필터에서 SecurityContext/Principal로 교체하세요.
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final PriceCache priceCache;
    private final PendingOrderRepository pendingOrderRepository;

    @PostMapping("/market")
    public Trade marketOrder(@RequestHeader("X-User-Id") Long userId, @Valid @RequestBody MarketOrderRequest req) {
        var tick = priceCache.get(req.market());
        if (tick == null) {
            throw new IllegalStateException("아직 해당 마켓의 시세를 받지 못했어요. 잠시 후 다시 시도해주세요");
        }
        return orderService.executeMarketOrder(userId, req.market(), Trade.Side.valueOf(req.side()), req.quantity(), tick.tradePrice());
    }

    @PostMapping("/limit")
    public PendingOrder limitOrder(@RequestHeader("X-User-Id") Long userId, @Valid @RequestBody LimitOrderRequest req) {
        return orderService.registerLimitOrder(userId, req.market(), PendingOrder.Side.valueOf(req.side()), req.targetPrice(), req.quantity());
    }

    @GetMapping("/limit")
    public List<PendingOrder> myLimitOrders(@RequestHeader("X-User-Id") Long userId) {
        return pendingOrderRepository.findAllByUserIdAndStatus(userId, PendingOrder.Status.PENDING);
    }

    @DeleteMapping("/limit/{id}")
    public void cancelLimitOrder(@PathVariable Long id) {
        PendingOrder order = pendingOrderRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("주문을 찾을 수 없어요"));
        order.cancel();
        pendingOrderRepository.save(order);
    }
}
