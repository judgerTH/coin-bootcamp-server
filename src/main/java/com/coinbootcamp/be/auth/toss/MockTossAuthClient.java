package com.coinbootcamp.be.auth.toss;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * mTLS 인증서/Client ID 발급 전까지 쓰는 목(mock) 구현체.
 * 실제 토스 서버를 호출하지 않고 매 요청마다 그럴듯한 더미 토큰/유저정보를 만들어 돌려준다 -
 * 로그인 콜백 흐름(토큰 교환 -> 사용자정보 조회 -> 이후 처리)을 실제 인증서 없이도 개발/테스트할 수 있게.
 *
 * 인증서가 발급되면 이 클래스를 지우거나 @Component를 떼고, {@link HttpTossAuthClient}에
 * @Component를 붙여서 교체한다 (둘 다 @Component면 TossAuthClient 빈이 중복돼서 기동이 실패한다).
 */
@Slf4j
@Component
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
