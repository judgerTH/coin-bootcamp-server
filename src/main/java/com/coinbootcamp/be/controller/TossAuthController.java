package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.auth.toss.TossAuthClient;
import com.coinbootcamp.be.auth.toss.TossTokenResponse;
import com.coinbootcamp.be.auth.toss.TossUserInfo;
import com.coinbootcamp.be.domain.User;
import com.coinbootcamp.be.domain.Wallet;
import com.coinbootcamp.be.dto.TossCallbackRequest;
import com.coinbootcamp.be.repository.UserRepository;
import com.coinbootcamp.be.repository.WalletRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 토스 로그인 콜백 (2026-08-26 실연동). 앱인토스 SDK의 appLogin()은 authorizationCode를
 * 브라우저 리다이렉트가 아니라 앱 안에서 JS로 직접 돌려주므로(FE의 lib/toss.ts 참고),
 * 프론트가 이 authorizationCode를 여기로 POST해서 전달하는 흐름이다.
 *
 * 토큰 교환 -> 사용자정보 조회 후 toss_user_key("toss-{토스 userKey}")로 findOrCreate하고,
 * 실제 users.id를 응답으로 돌려준다. 프론트는 이 id를 setUserId()로 저장해서 이후 모든 요청에
 * X-User-Id 헤더로 그대로 실어 보내고, HeaderUserIdentityResolver가 실제 id로 인식해서
 * 조회한다 (별도의 세션/쿠키/JWT 없이 기존 X-User-Id 방식을 그대로 재사용하는 최소 구현).
 */
@Slf4j
@RestController
@RequestMapping("/auth/toss")
@RequiredArgsConstructor
public class TossAuthController {

    private static final String TOSS_KEY_PREFIX = "toss-";

    private final TossAuthClient tossAuthClient;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;

    @Value("${app.wallet.initial-krw}")
    private BigDecimal initialKrw;

    @PostMapping("/callback")
    @Transactional
    public ResponseEntity<Map<String, Object>> callback(@Valid @RequestBody TossCallbackRequest req) {
        TossTokenResponse token = tossAuthClient.exchangeToken(req.authorizationCode(), req.referrer());
        TossUserInfo userInfo = tossAuthClient.fetchUserInfo(token.accessToken());

        String tossUserKey = TOSS_KEY_PREFIX + userInfo.userKey();
        User user = userRepository.findByTossUserKey(tossUserKey)
                .orElseGet(() -> provision(tossUserKey, userInfo.nickname()));

        log.info("토스 로그인 완료 - userId={}, tossUserKey={}", user.getId(), tossUserKey);
        return ResponseEntity.ok(Map.of(
                "userId", user.getId(),
                "nickname", user.getNickname() == null ? "" : user.getNickname()
        ));
    }

    private User provision(String tossUserKey, String nickname) {
        User user = userRepository.save(new User(tossUserKey, nickname));
        walletRepository.save(new Wallet(user, initialKrw));
        return user;
    }
}
