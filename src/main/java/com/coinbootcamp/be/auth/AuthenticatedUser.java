package com.coinbootcamp.be.auth;

/**
 * 현재 요청을 보낸 유저. 컨트롤러는 이것만 바라보고, 실제로 "누가 요청했는지"를
 * 알아내는 방법(지금은 X-User-Id 헤더, 나중은 토스 로그인 세션)은 {@link UserIdentityResolver}
 * 구현체 안에 갇혀 있다.
 */
public record AuthenticatedUser(Long id) {
}
