package com.coinbootcamp.be.config;

/**
 * 앱인토스 미니앱 프론트가 실제로 호스팅되는 오리진 + 로컬 개발용 오리진.
 *
 * 앱인토스는 프론트엔드를 자체 도메인에 호스팅해요(우리가 별도 도메인을 붙이는 게 아님):
 *   - 실제 서비스: *.apps.tossmini.com (SDK 1.x~2.x) / *.web.tossmini.com (SDK 3.x)
 *   - 테스트(샌드박스): *.private-apps.tossmini.com / *.private-web.tossmini.com
 *
 * 백엔드(이 서버)는 우리가 직접 도메인+HTTPS로 공개하고, 위 오리진들의 CORS 요청만 허용해요.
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
}
