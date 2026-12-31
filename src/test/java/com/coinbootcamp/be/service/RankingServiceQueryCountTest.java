package com.coinbootcamp.be.service;

import com.coinbootcamp.be.domain.Holding;
import com.coinbootcamp.be.domain.RankingSnapshot;
import com.coinbootcamp.be.domain.User;
import com.coinbootcamp.be.domain.Wallet;
import com.coinbootcamp.be.dto.PriceTick;
import com.coinbootcamp.be.dto.RankingEntryDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 랭킹 조회가 유저 수에 비례해 쿼리를 날리지 않는지(N+1) 확인한다.
 * 실제 운영과 같은 PostgreSQL에 붙어서 돌린다 (application.yml의 DB_* 환경변수 사용, 기존 contextLoads와 동일).
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({RankingService.class, PriceCache.class})
class RankingServiceQueryCountTest {

    @Autowired
    RankingService rankingService;
    @Autowired
    PriceCache priceCache;
    @Autowired
    EntityManager em;
    @Autowired
    EntityManagerFactory emf;

    @BeforeEach
    void prices() {
        priceCache.update(tick("KRW-BTC", "100000000"));
        priceCache.update(tick("KRW-ETH", "5000000"));
    }

    @Test
    void 유저가_늘어도_랭킹_조회_쿼리_수는_그대로다() {
        long q10First = 0, q10Second = 0, q50First = 0, q50Second = 0;

        seedUsers(10);
        q10First = countQueries(RankingSnapshot.Period.DAILY);   // 기준점이 없어 새로 저장하는 첫 조회
        q10Second = countQueries(RankingSnapshot.Period.DAILY);  // 기준점이 있는 평소 조회

        seedUsers(40); // 총 50명
        q50First = countQueries(RankingSnapshot.Period.WEEKLY);
        q50Second = countQueries(RankingSnapshot.Period.WEEKLY);

        System.out.printf("[ranking query count] users=10 first=%d second=%d | users=50 first=%d second=%d%n",
                q10First, q10Second, q50First, q50Second);

        // 평소 조회(기준점이 이미 있음)는 유저 수와 상관없이 같아야 한다.
        assertThat(q50Second).isEqualTo(q10Second);
    }

    @Test
    void 수익률_순으로_정렬하고_기준점이_없으면_현재값으로_만든다() {
        seedUsers(3);
        List<RankingEntryDto> first = rankingService.ranking(RankingSnapshot.Period.DAILY);
        assertThat(first).hasSize(3);
        assertThat(first).allSatisfy(e -> assertThat(e.pnl()).isEqualByComparingTo(BigDecimal.ZERO));

        // 시세가 오르면 BTC를 가장 많이 가진 유저가 1등
        priceCache.update(tick("KRW-BTC", "110000000"));
        em.flush();
        em.clear();
        List<RankingEntryDto> second = rankingService.ranking(RankingSnapshot.Period.DAILY);
        assertThat(second.get(0).pnlRate()).isGreaterThan(second.get(1).pnlRate());
        assertThat(second.get(1).pnlRate()).isGreaterThan(second.get(2).pnlRate());
        assertThat(second).extracting(RankingEntryDto::rank).containsExactly(1, 2, 3);
    }

    @Test
    void 자정_스냅샷은_없는_유저_것만_만든다() {
        seedUsers(5);
        rankingService.snapshotAtMidnight();
        em.flush();
        em.clear();
        long afterFirst = em.createQuery("select count(s) from RankingSnapshot s where s.period = :p", Long.class)
                .setParameter("p", RankingSnapshot.Period.DAILY).getSingleResult();

        rankingService.snapshotAtMidnight(); // 두 번 돌아도 중복 생성 없음
        em.flush();
        em.clear();
        long afterSecond = em.createQuery("select count(s) from RankingSnapshot s where s.period = :p", Long.class)
                .setParameter("p", RankingSnapshot.Period.DAILY).getSingleResult();

        assertThat(afterFirst).isEqualTo(5);
        assertThat(afterSecond).isEqualTo(5);
    }

    private int seq = 0;

    private void seedUsers(int count) {
        for (int i = 0; i < count; i++) {
            seq++;
            User user = new User("test-key-" + seq, "user" + seq);
            em.persist(user);
            em.persist(new Wallet(user, new BigDecimal("1000000")));
            Holding btc = new Holding(user.getId(), "KRW-BTC");
            btc.applyBuy(new BigDecimal("0.0" + (seq % 9 + 1)), new BigDecimal("100000000"));
            em.persist(btc);
            Holding eth = new Holding(user.getId(), "KRW-ETH");
            eth.applyBuy(BigDecimal.ONE, new BigDecimal("5000000"));
            em.persist(eth);
        }
        em.flush();
        em.clear();
    }

    private long countQueries(RankingSnapshot.Period period) {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        rankingService.ranking(period);
        em.flush();
        em.clear();
        return stats.getPrepareStatementCount();
    }

    private static PriceTick tick(String market, String price) {
        BigDecimal p = new BigDecimal(price);
        return new PriceTick(market, p, p, BigDecimal.ZERO, "EVEN", 0L, BigDecimal.ZERO);
    }
}
