package com.coinbootcamp.be.auth.toss;

/**
 * 토스 로그인 서버 연동을 추상화한다. 실제 구현은 mTLS 인증서 + Client ID가 발급된 뒤
 * {@link HttpTossAuthClient}에 채워 넣는다 - 그 전까지는 {@link MockTossAuthClient}가
 * 이 인터페이스의 유일한 활성 구현체라 로그인 화면/콜백 흐름을 실제 토스 서버 없이 개발/테스트할 수 있다.
 */
public interface TossAuthClient {

    /** appLogin()이 돌려준 authorizationCode를 토스 access/refresh 토큰으로 교환한다. */
    TossTokenResponse exchangeToken(String authorizationCode, TossLoginReferrer referrer);

    /** 발급받은 access token으로 토스 사용자정보(userKey 등)를 조회한다. */
    TossUserInfo fetchUserInfo(String accessToken);
}
