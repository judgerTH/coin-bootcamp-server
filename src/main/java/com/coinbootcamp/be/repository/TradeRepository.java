package com.coinbootcamp.be.repository;

import com.coinbootcamp.be.domain.Trade;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TradeRepository extends JpaRepository<Trade, Long> {
    List<Trade> findAllByUserIdOrderByExecutedAtDesc(Long userId);

    /** 관리자 리셋 전용. */
    void deleteAllByUserId(Long userId);
}
