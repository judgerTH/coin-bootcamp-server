package com.coinbootcamp.be.auth;

import com.coinbootcamp.be.exception.UnauthorizedException;
import com.coinbootcamp.be.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * X-User-Id 헤더로 이미 존재하는 유저를 찾아준다 - 계정은 여기서 절대 새로 만들지 않는다.
 *
 * (정정 2026-08-26) 예전엔 헤더 값이 숫자인데 해당 id가 없으면 "dev-{헤더값}"이라는 임시
 * 계정을 그 자리에서 자동 생성해줬다. 그런데 이 앱은 이제 실제 토스 로그인(TossAuthController)이
 * 있고, 프론트는 로그인 성공 후에만 실제 users.id를 X-User-Id로 보낸다(lib/toss.ts 참고) -
 * 그러니 여기서 못 찾은 값은 "아직 로그인 안 한 사람" 또는 "예전에 저장해둔 값이 무효해진
 * 경우"일 뿐이지, 새 계정을 만들어줄 이유가 없다. 실제로 DB를 초기화한 뒤 브라우저에 남아있던
 * 예전 userId가 X-User-Id로 그대로 전송되면서, 로그인을 한 번만 했는데 계정이 2개(자동
 * 생성된 dev 계정 + 실제 토스 계정)로 늘어나는 사고가 있었다 - 이 자동 생성 로직이 원인이었다.
 *
 * 계정 생성은 오직 TossAuthController.provision()에서만 일어난다. 로그인이 안 된 상태에서
 * 이 리졸버를 거치는 API를 호출하면 401(UnauthorizedException)을 던지고, 프론트는 그 시점에
 * AuthContext.ensureLoggedIn()으로 실제 로그인을 띄운다.
 */
@Component
@RequiredArgsConstructor
public class HeaderUserIdentityResolver implements UserIdentityResolver {

    private static final String HEADER_NAME = "X-User-Id";

    private final UserRepository userRepository;

    @Override
    public AuthenticatedUser resolve(HttpServletRequest request) {
        String raw = request.getHeader(HEADER_NAME);
        if (raw == null || raw.isBlank() || !raw.chars().allMatch(Character::isDigit)) {
            throw new UnauthorizedException("로그인이 필요해요");
        }

        return userRepository.findById(Long.valueOf(raw))
                .map(u -> new AuthenticatedUser(u.getId()))
                .orElseThrow(() -> new UnauthorizedException("로그인이 필요해요"));
    }
}
