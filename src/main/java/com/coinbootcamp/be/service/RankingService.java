package com.coinbootcamp.be.service;

import com.coinbootcamp.be.domain.Holding;
import com.coinbootcamp.be.domain.RankingSnapshot;
import com.coinbootcamp.be.domain.User;
import com.coinbootcamp.be.domain.Wallet;
import com.coinbootcamp.be.dto.PriceTick;
import com.coinbootcamp.be.dto.RankingEntryDto;
import com.coinbootcamp.be.repository.HoldingRepository;
import com.coinbootcamp.be.repository.RankingSnapshotRepository;
import com.coinbootcamp.be.repository.UserRepository;
import com.coinbootcamp.be.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 기간별(일/주/월) 수익률 랭킹.
 *
 * "지금 총자산"은 절대 저장하지 않고 조회할 때마다 그 순간 라이브 시세(PriceCache)로 다시 계산한다.
 * 기간마다 달라지는 건 "그 기간이 시작할 때 자산이 얼마였는가"(기준점)뿐이고, 그건
 * ranking_snapshots에 한 번 찍어두고 계속 재사용한다.
 *
 * 기준점은 두 경로로 채워진다:
 *  1) snapshotAtMidnight() - 자정/매주 월요일 0시/매달 1일 0시에 그 시점 존재하는 모든 유저에 대해
 *     한 번에 찍는다 (정확한 기준).
 *  2) baselineFor() - 스케줄러가 아직 못 찍은 상태(기능 배포 첫날, 또는 그 사이 새로 생긴 유저)에서
 *     랭킹을 조회하면, 그 자리에서 "지금 값"을 기준점으로 즉석 생성한다 - 유저가 1명이어도 바로
 *     등수가 뜨는 이유. (배포 첫날은 기준점이 '자정 값'이 아니라 '최초 조회 시각 값'이 되는 오차가
 *     있을 수 있는데, 다음 기간부터는 스케줄러가 정확한 자정 기준으로 찍으므로 하루 지나면 사라진다.)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RankingService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final HoldingRepository holdingRepository;
    private final RankingSnapshotRepository rankingSnapshotRepository;
    private final PriceCache priceCache;

    public List<RankingEntryDto> ranking(RankingSnapshot.Period period) {
        LocalDate periodStart = periodStart(period, LocalDate.now(KST));

        // 유저마다 지갑/보유코인/기준점을 따로 조회하면 유저 N명에 쿼리가 1 + 3N번 나간다(N+1).
        // 그래서 테이블마다 한 번씩만 읽어서 메모리에서 userId로 묶는다 - 유저 수와 상관없이 조회 쿼리는 4번.
        List<User> users = userRepository.findAll();
        Map<Long, BigDecimal> currentValues = currentAssetValues();
        Map<Long, BigDecimal> baselines = baselinesOf(period, periodStart);

        List<RankingSnapshot> newBaselines = new ArrayList<>();
        List<Ranked> ranked = new ArrayList<>(users.size());
        for (User user : users) {
            BigDecimal current = currentValues.getOrDefault(user.getId(), BigDecimal.ZERO);
            BigDecimal baseline = baselines.get(user.getId());
            if (baseline == null) {
                // 기준점이 없으면(배포 첫날, 새로 생긴 유저) 지금 값을 기준점으로 즉석 생성한다.
                newBaselines.add(new RankingSnapshot(user.getId(), period, periodStart, current));
                baseline = current;
            }
            ranked.add(toRanked(user, current, baseline));
        }
        if (!newBaselines.isEmpty()) {
            rankingSnapshotRepository.saveAll(newBaselines);
        }
        ranked.sort(Comparator.comparing(Ranked::pnlRate).reversed());

        List<RankingEntryDto> result = new ArrayList<>(ranked.size());
        for (int i = 0; i < ranked.size(); i++) {
            Ranked r = ranked.get(i);
            result.add(new RankingEntryDto(i + 1, r.userId(), r.displayName(), r.totalAssets(), r.pnl(), r.pnlRate()));
        }
        return result;
    }

    private record Ranked(Long userId, String displayName, BigDecimal totalAssets, BigDecimal pnl, BigDecimal pnlRate) {
    }

    private Ranked toRanked(User user, BigDecimal current, BigDecimal baseline) {
        BigDecimal pnl = current.subtract(baseline);
        BigDecimal pnlRate = baseline.signum() > 0 ? pnl.divide(baseline, 6, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        return new Ranked(user.getId(), displayName(user), current, pnl, pnlRate);
    }

    /**
     * "테스터"는 실제 닉네임이 아니라 예전 HeaderUserIdentityResolver가 모든 dev 계정에 똑같이
     * 박아 넣던 고정값이라(지금은 안 그럼), 그 값 그대로면 유저마다 다르게 구분되도록 id를 붙인다.
     */
    private String displayName(User user) {
        String nickname = user.getNickname();
        boolean generic = nickname == null || nickname.isBlank() || nickname.equals("테스터");
        return generic ? "테스터#" + user.getId() : nickname;
    }

    /**
     * 모든 유저의 현재 평가자산(원화 잔고 + 보유코인 x 라이브 시세)을 userId별로 계산한다.
     * 지갑 전체 1번, 보유코인 전체 1번만 읽는다.
     * walletRepository.findByUserId()는 체결 처리 전용 PESSIMISTIC_WRITE 락이 걸려 있어서 여기선 쓰지 않는다 -
     * 랭킹은 그냥 읽기라 잠글 이유가 없다.
     */
    private Map<Long, BigDecimal> currentAssetValues() {
        Map<Long, BigDecimal> values = new HashMap<>();
        for (Wallet wallet : walletRepository.findAll()) {
            values.merge(wallet.getUserId(), wallet.getKrwBalance(), BigDecimal::add);
        }
        for (Holding holding : holdingRepository.findAll()) {
            values.merge(holding.getUserId(), holdingValue(holding), BigDecimal::add);
        }
        return values;
    }

    private BigDecimal holdingValue(Holding h) {
        PriceTick tick = priceCache.get(h.getMarket());
        if (tick == null) return BigDecimal.ZERO; // 아직 시세를 못 받은 종목 - 사실상 없음
        return h.getQuantity().multiply(tick.tradePrice());
    }

    /** 해당 기간의 기준점을 한 번에 읽어 userId -> 기준 자산으로 돌려준다. */
    private Map<Long, BigDecimal> baselinesOf(RankingSnapshot.Period period, LocalDate periodStart) {
        Map<Long, BigDecimal> baselines = new HashMap<>();
        for (RankingSnapshot s : rankingSnapshotRepository.findAllByPeriodAndPeriodStart(period, periodStart)) {
            baselines.put(s.getUserId(), s.getAssetValue());
        }
        return baselines;
    }

    private LocalDate periodStart(RankingSnapshot.Period period, LocalDate today) {
        return switch (period) {
            case DAILY -> today;
            case WEEKLY -> today.minusDays(today.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue());
            case MONTHLY -> today.withDayOfMonth(1);
        };
    }

    /** 매일 자정(KST) - 그날의 DAILY 기준점을 모든 유저에 대해 찍는다. 월요일이면 WEEKLY도, 1일이면 MONTHLY도 같이. */
    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    @Transactional
    public void snapshotAtMidnight() {
        LocalDate today = LocalDate.now(KST);
        List<User> users = userRepository.findAll();
        log.info("랭킹 자정 스냅샷 시작 - 유저 {}명, 날짜 {}", users.size(), today);

        Map<Long, BigDecimal> values = currentAssetValues();
        List<RankingSnapshot> toSave = new ArrayList<>();
        addMissingSnapshots(users, RankingSnapshot.Period.DAILY, today, values, toSave);
        if (today.getDayOfWeek() == DayOfWeek.MONDAY) {
            addMissingSnapshots(users, RankingSnapshot.Period.WEEKLY, today, values, toSave);
        }
        if (today.getDayOfMonth() == 1) {
            addMissingSnapshots(users, RankingSnapshot.Period.MONTHLY, today, values, toSave);
        }
        rankingSnapshotRepository.saveAll(toSave);
    }

    /** 이미 기준점이 있는 유저는 건너뛰고(조회 1번으로 확인), 없는 유저 것만 toSave에 담는다. */
    private void addMissingSnapshots(List<User> users, RankingSnapshot.Period period, LocalDate periodStart,
                                     Map<Long, BigDecimal> values, List<RankingSnapshot> toSave) {
        Set<Long> existing = baselinesOf(period, periodStart).keySet();
        for (User user : users) {
            if (existing.contains(user.getId())) continue;
            toSave.add(new RankingSnapshot(user.getId(), period, periodStart,
                    values.getOrDefault(user.getId(), BigDecimal.ZERO)));
        }
    }
}
