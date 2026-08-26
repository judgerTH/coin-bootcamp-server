package com.coinbootcamp.be.auth.toss;

import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

/**
 * 실제 토스 서버 연동 전까지 쓰던 목(mock) 구현체 - 2026-08-26부터 {@link HttpTossAuthClient}로
 * 교체되어 더 이상 빈으로 등록되지 않는다 (@Component 제거함). 로컬에서 토스 서버 없이
 * 로그인 콜백 흐름만 확인하고 싶을 때 참고용으로 남겨둔다: 다시 쓰려면 이 클래스에 @Component를
 * 붙이고 HttpTossAuthClient의 @Component를 떼면 된다 (둘 다 빈이면 기동이 실패한다).
 */
@Slf4j
public class MockTossAuthClient implements TossAuthClient {

    @Override
    public TossTokenResponse exchangeToken(String authorizationCode, TossLoginReferrer referrer) {
        log.info("[MOCK] 토스 토큰 교환 요청 - authorizationCode={}, referrer={}", authorizationCode, referrer);
        return new TossTokenResponse("mock-access-token-" + UUID.randomUUID(), "mock-refresh-token", 3600);
    }

    @Override
    public TossUserInfo fetchUserInfo(String accessToken) {
        log.info("[MOCK] 토스 사용자정보 조회 요청 - accessToken={}", accessToken);
        return new TossUserInfo("mock-toss-user-" + Math.abs(accessToken.hashCode()), "목유저");
    }
}
