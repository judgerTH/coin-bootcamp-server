package com.coinbootcamp.be.auth;

import com.coinbootcamp.be.domain.User;
import com.coinbootcamp.be.domain.Wallet;
import com.coinbootcamp.be.repository.UserRepository;
import com.coinbootcamp.be.repository.WalletRepository;
import com.coinbootcamp.be.service.NicknameGenerator;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * TODO: 토스 로그인 연동 후에는 세션/쿠키 기반 구현체로 교체(또는 병행)하고 이 구현체는 제거한다.
 * 지금은 X-User-Id 헤더로 유저를 식별하는 임시 방식인데, 헤더 값을 users.id로 바로 쓸 수는 없다 -
 * users.id는 DB가 자동 채번(BIGSERIAL)하는 값이라 클라이언트가 임의의 숫자를 지정할 수 없기 때문.
 * 그래서 헤더 값을 dev 전용 toss_user_key("dev-{헤더값}")로 취급해서 findOrCreate하고, 실제로
 * 생성된 users.id를 돌려준다. 처음 보는 헤더 값이면 이 자리에서 유저+지갑을 같이 만든다 -
 * 지갑이 아예 없어서 포트폴리오 조회가 400으로 실패하던 버그가 바로 이 부분이 원인이었다.
 */
@Component
@RequiredArgsConstructor
public class HeaderUserIdentityResolver implements UserIdentityResolver {

    private static final String HEADER_NAME = "X-User-Id";
    private static final String DEV_KEY_PREFIX = "dev-";

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;

    @Value("${app.wallet.initial-krw}")
    private BigDecimal initialKrw;

    @Override
    @Transactional
    public AuthenticatedUser resolve(HttpServletRequest request) {
        String raw = request.getHeader(HEADER_NAME);
        if (raw == null || raw.isBlank()) {
            throw new IllegalStateException(HEADER_NAME + " 헤더가 필요해요");
        }

        // 토스 로그인을 마친 유저는 TossAuthController가 돌려준 실제 users.id를 그대로
        // X-User-Id로 보낸다 (lib/toss.ts의 setUserId 참고) - 그 id로 유저가 존재하면 그걸 쓴다.
        // 숫자인데 존재하지 않으면(아직 dev 단계) 아래 dev 임시 식별 흐름으로 넘어간다.
        if (raw.chars().allMatch(Character::isDigit)) {
            var byId = userRepository.findById(Long.valueOf(raw));
            if (byId.isPresent()) {
                return new AuthenticatedUser(byId.get().getId());
            }
        }

        String devKey = DEV_KEY_PREFIX + raw;
        User user = userRepository.findByTossUserKey(devKey)
                .orElseGet(() -> provision(devKey));
        return new AuthenticatedUser(user.getId());
    }

    private User provision(String devKey) {
        // (정정 2026-08-26) 예전엔 nickname을 비워두고 RankingService.displayName()이
        // "테스터#{id}"로 채워줬는데, 그러면 화면에 DB 기본키(users.id)가 그대로 노출된다.
        // 대신 여기서 바로 무작위 닉네임을 지어준다 - 사용자는 나중에 마이페이지에서 바꿀 수 있다.
        User user = userRepository.save(new User(devKey, NicknameGenerator.generate()));
        walletRepository.save(new Wallet(user, initialKrw));
        return user;
    }
}
