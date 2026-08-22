package com.coinbootcamp.be.auth.toss;

/** 토스 사용자정보 조회 결과 중 우리가 쓰는 부분. users 테이블의 toss_user_key/nickname과 1:1로 맞춘다. */
public record TossUserInfo(
        String userKey,
        String nickname
) {
}
