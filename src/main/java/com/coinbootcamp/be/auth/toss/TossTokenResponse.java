package com.coinbootcamp.be.auth.toss;

/** 인가 코드를 토스 서버와 교환해서 받는 토큰. 실제 필드 구성은 발급받을 API 문서를 보고 맞춰야 한다. */
public record TossTokenResponse(
        String accessToken,
        String refreshToken,
        long expiresInSeconds
) {
}
