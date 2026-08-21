package com.coinbootcamp.be.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 앱인토스 미니앱 프론트가 실제로 호스팅되는 오리진 + 로컬 개발용 오리진.
 *
 * 앱인토스는 프론트엔드를 자체 도메인에 호스팅해요(우리가 별도 도메인을 붙이는 게 아님):
 *   - 실제 서비스: *.apps.tossmini.com (SDK 1.x~2.x) / *.web.tossmini.com (SDK 3.x)
 *   - 테스트(샌드박스): *.private-apps.tossmini.com / *.private-web.tossmini.com
 *
 * 백엔드(이 서버)는 우리가 직접 도메인+HTTPS로 공개하고, 위 오리진들의 CORS 요청만 허용해요.
 *
 * 그 외에 허용할 오리진(예: 개발 중 눈으로 확인하는 웹 프리뷰 도메인)은 코드에 박지 않고
 * CORS_ALLOWED_ORIGINS 환경변수에 콤마로 구분해서 넣어요.
 * REST(WebConfig)와 WebSocket(WebSocketConfig)이 모두 이 클래스의 allPatterns()를 쓰기 때문에,
 * 환경변수 하나만 바꾸면 두 경로에 동시에 적용돼요.
 */
public final class CorsOrigins {

    public static final String[] DEFAULT_PATTERNS = {
            "https://*.apps.tossmini.com",
            "https://*.web.tossmini.com",
            "https://*.private-apps.tossmini.com",
            "https://*.private-web.tossmini.com",
            "http://localhost:*"
    };

    private CorsOrigins() {
    }

    /** 기본 허용 오리진 + CORS_ALLOWED_ORIGINS 환경변수로 추가된 오리진. */
    public static String[] allPatterns() {
        List<String> patterns = new ArrayList<>(Arrays.asList(DEFAULT_PATTERNS));

        String extra = System.getenv("CORS_ALLOWED_ORIGINS");
        if (extra != null && !extra.isBlank()) {
            for (String origin : extra.split(",")) {
                String trimmed = origin.trim();
                if (!trimmed.isEmpty()) {
                    patterns.add(trimmed);
                }
            }
        }
        return patterns.toArray(new String[0]);
    }
}
