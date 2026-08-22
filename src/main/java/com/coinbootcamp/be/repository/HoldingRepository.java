package com.coinbootcamp.be.repository;

import com.coinbootcamp.be.domain.Holding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface HoldingRepository extends JpaRepository<Holding, Holding.HoldingId> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Holding> findByUserIdAndMarket(Long userId, String market);

    List<Holding> findAllByUserId(Long userId);

    /** 관리자 리셋 전용. */
    void deleteAllByUserId(Long userId);
}
