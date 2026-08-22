package com.coinbootcamp.be.auth.toss;

/**
 * 실제 토스 서버(mTLS)를 호출하는 구현체 자리. mTLS 인증서/Client ID가 아직 발급 전이라
 * 일부러 @Component를 붙이지 않았다 - 이 상태로는 스프링이 빈으로 등록하지 않으므로
 * {@link MockTossAuthClient}만 활성 구현체로 남는다.
 *
 * 인증서 발급되면 할 일:
 *  1) 클라이언트 인증서(.p12 등)를 KeyStore로 로드해서 mTLS SSLContext 구성
 *     (경로는 application.yml의 app.toss.mtls-cert-path / mtls-key-path로 주입할 예정 - 지금은 빈 값)
 *  2) 그 SSLContext를 붙인 HttpClient로 토스 토큰 교환 / 사용자정보 조회 엔드포인트 호출
 *     - 정확한 엔드포인트 경로/요청·응답 스키마는 아직 모른다. 인증서와 같이 오는 API 문서를 봐야 한다.
 *  3) 이 클래스에 @Component를 붙이고 MockTossAuthClient의 @Component를 떼거나 삭제한다.
 */
public class HttpTossAuthClient implements TossAuthClient {

    @Override
    public TossTokenResponse exchangeToken(String authorizationCode, TossLoginReferrer referrer) {
        throw new UnsupportedOperationException("토스 mTLS 인증서 발급 후 구현 예정");
    }

    @Override
    public TossUserInfo fetchUserInfo(String accessToken) {
        throw new UnsupportedOperationException("토스 mTLS 인증서 발급 후 구현 예정");
    }
}
