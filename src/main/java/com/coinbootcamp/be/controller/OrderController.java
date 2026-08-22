package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.auth.AuthenticatedUser;
import com.coinbootcamp.be.auth.CurrentUser;
import com.coinbootcamp.be.domain.PendingOrder;
import com.coinbootcamp.be.domain.Trade;
import com.coinbootcamp.be.dto.LimitOrderRequest;
import com.coinbootcamp.be.dto.MarketOrderRequest;
import com.coinbootcamp.be.dto.PendingOrderDto;
import com.coinbootcamp.be.dto.TradeDto;
import com.coinbootcamp.be.repository.PendingOrderRepository;
import com.coinbootcamp.be.service.OrderService;
import com.coinbootcamp.be.service.PriceCache;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final PriceCache priceCache;
    private final PendingOrderRepository pendingOrderRepository;

    @PostMapping("/market")
    public ResponseEntity<TradeDto> marketOrder(@CurrentUser AuthenticatedUser user, @Valid @RequestBody MarketOrderRequest req) {
        var tick = priceCache.get(req.market());
        if (tick == null) {
            throw new IllegalStateException("아직 해당 마켓의 시세를 받지 못했어요. 잠시 후 다시 시도해주세요");
        }
        Trade trade = orderService.executeMarketOrder(user.id(), req.market(), Trade.Side.valueOf(req.side()), req.quantity(), tick.tradePrice());
        return ResponseEntity.ok(TradeDto.from(trade));
    }

    @PostMapping("/limit")
    public ResponseEntity<PendingOrderDto> limitOrder(@CurrentUser AuthenticatedUser user, @Valid @RequestBody LimitOrderRequest req) {
        PendingOrder order = orderService.registerLimitOrder(user.id(), req.market(), PendingOrder.Side.valueOf(req.side()), req.targetPrice(), req.quantity());
        return ResponseEntity.ok(PendingOrderDto.from(order));
    }

    @GetMapping("/limit")
    public ResponseEntity<List<PendingOrderDto>> myLimitOrders(@CurrentUser AuthenticatedUser user) {
        List<PendingOrderDto> orders = pendingOrderRepository.findAllByUserIdAndStatus(user.id(), PendingOrder.Status.PENDING)
                .stream()
                .map(PendingOrderDto::from)
                .toList();
        return ResponseEntity.ok(orders);
    }

    @DeleteMapping("/limit/{id}")
    public ResponseEntity<Void> cancelLimitOrder(@PathVariable Long id) {
        PendingOrder order = pendingOrderRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("주문을 찾을 수 없어요"));
        order.cancel();
        pendingOrderRepository.save(order);
        return ResponseEntity.noContent().build();
    }
}
