package com.coinbootcamp.be.auth;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 현재 요청의 유저를 식별하는 방법을 추상화한다.
 *
 * 지금은 {@link HeaderUserIdentityResolver}(X-User-Id 헤더) 하나뿐이지만, 토스 로그인이
 * 붙으면 세션/쿠키 기반 구현체로 교체하면 된다 - 컨트롤러는 {@link CurrentUser} /
 * {@link AuthenticatedUser}만 바라보므로 이 구현체를 갈아끼워도 컨트롤러 코드는 그대로다.
 */
public interface UserIdentityResolver {
    AuthenticatedUser resolve(HttpServletRequest request);
}
