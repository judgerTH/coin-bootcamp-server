package com.coinbootcamp.be.repository;

import com.coinbootcamp.be.domain.RankingSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RankingSnapshotRepository extends JpaRepository<RankingSnapshot, Long> {
    Optional<RankingSnapshot> findByUserIdAndPeriodAndPeriodStart(Long userId, RankingSnapshot.Period period, LocalDate periodStart);
    List<RankingSnapshot> findAllByPeriodAndPeriodStart(RankingSnapshot.Period period, LocalDate periodStart);
}
