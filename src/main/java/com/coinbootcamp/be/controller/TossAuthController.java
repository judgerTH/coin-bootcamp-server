package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.auth.toss.TossAuthClient;
import com.coinbootcamp.be.auth.toss.TossTokenResponse;
import com.coinbootcamp.be.auth.toss.TossUserInfo;
import com.coinbootcamp.be.dto.TossCallbackRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 토스 로그인 콜백 스켈레톤. 토스 개발자 콘솔에 redirect_uri로 등록해서 쓸 엔드포인트인데,
 * 앱인토스 SDK의 appLogin()은 authorizationCode를 브라우저 리다이렉트가 아니라 앱 안에서
 * JS로 직접 돌려주므로(FE의 appLogin() 참고), 실제로는 프론트가 이 authorizationCode를
 * 여기로 POST해서 전달하는 흐름이 된다.
 *
 * 지금은 TossAuthClient가 목(mock) 구현체라 토큰 교환/사용자정보 조회까지만 (가짜로) 확인하고 끝난다.
 *
 * TODO(mTLS 인증서 발급 후):
 *  - users 테이블에서 toss_user_key로 조회, 없으면 새로 생성(findOrCreate)
 *  - 우리 앱 세션/토큰 발급 (쿠키 or JWT - 아직 미정, 발급 방식 정해지면 결정)
 *  - UserIdentityResolver의 토스 세션 기반 구현체를 만들어서 HeaderUserIdentityResolver와 교체
 */
@Slf4j
@RestController
@RequestMapping("/auth/toss")
@RequiredArgsConstructor
public class TossAuthController {

    private final TossAuthClient tossAuthClient;

    @PostMapping("/callback")
    public ResponseEntity<Void> callback(@Valid @RequestBody TossCallbackRequest req) {
        TossTokenResponse token = tossAuthClient.exchangeToken(req.authorizationCode(), req.referrer());
        TossUserInfo userInfo = tossAuthClient.fetchUserInfo(token.accessToken());
        log.info("토스 로그인 콜백 수신 (아직 목 데이터 - 세션/유저 upsert 미구현): userKey={}, nickname={}",
                userInfo.userKey(), userInfo.nickname());
        return ResponseEntity.ok().build();
    }
}
