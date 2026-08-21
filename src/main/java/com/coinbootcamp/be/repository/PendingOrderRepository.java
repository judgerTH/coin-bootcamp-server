package com.coinbootcamp.be.repository;

import com.coinbootcamp.be.domain.PendingOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PendingOrderRepository extends JpaRepository<PendingOrder, Long> {
    List<PendingOrder> findAllByMarketAndStatus(String market, PendingOrder.Status status);
    List<PendingOrder> findAllByUserIdAndStatus(Long userId, PendingOrder.Status status);
}
