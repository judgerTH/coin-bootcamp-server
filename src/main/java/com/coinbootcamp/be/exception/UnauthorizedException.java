package com.coinbootcamp.be.exception;

/**
 * 로그인이 안 된 상태(또는 존재하지 않는 계정)로 로그인이 필요한 API를 호출했을 때 던진다
 * (2026-08-26 추가). HeaderUserIdentityResolver 참고 - 예전엔 이런 경우에 그냥 새 계정을
 * 자동으로 만들어버렸는데, 그게 "로그인도 안 했는데 계정이 생기는" 사고의 원인이었다.
 */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
