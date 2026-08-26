package com.coinbootcamp.be.auth.toss;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

/**
 * 실제 토스 서버를 호출하는 구현체 (2026-08-26 실연동, 사업자등록 완료 + 콘솔에서 복호화 키
 * 발급받은 뒤 작성). mTLS 인증서나 별도 Client ID는 필요 없다 - 앱인토스 미니앱의 토스 로그인은
 * appLogin() SDK로 받은 authorizationCode를 아래 두 API에 그대로 넘기는 방식이고, 콘솔이
 * 발급하는 건 사용자정보 복호화용 키뿐이다 (공식 문서
 * developers-apps-in-toss.toss.im/documentation/common/authentication/toss-login 확인).
 *
 * - 토큰 교환: POST https://apps-in-toss-api.toss.im/api-partner/v1/apps-in-toss/user/oauth2/generate-token
 * - 사용자정보 조회: GET  https://apps-in-toss-api.toss.im/api-partner/v1/apps-in-toss/user/oauth2/login-me
 *   (Authorization: Bearer {accessToken})
 *
 * 사용자정보 응답의 name/phone/... 필드는 AES-256-GCM으로 암호화되어 온다. 암호문을 base64
 * 디코딩한 결과의 맨 앞 12바이트가 IV, 나머지가 실제 암호문+태그(16바이트)다. 복호화 키(base64)와
 * AAD(콘솔 등록값, 없으면 빈 문자열)로 복호화한다.
 */
@Slf4j
@Component
public class HttpTossAuthClient implements TossAuthClient {

    private static final String BASE_URL = "https://apps-in-toss-api.toss.im";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_BITS = 128;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    // 이 프로젝트엔 스프링이 자동 등록해주는 ObjectMapper 빈이 없어서(스타터 구성상 Jackson
    // 자동설정이 안 붙음 - 기동 시 "No qualifying bean of type ObjectMapper" 에러로 확인됨),
    // 빈 주입 대신 이 클래스 전용으로 직접 만들어 쓴다. 이 클래스가 다루는 JSON은 단순 필드
    // 몇 개뿐이라 특별한 모듈(JSR310 등) 없이도 충분하다.
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 콘솔 > 토스 로그인 > 등록하기 화면에서 이메일로 발급받는 값. .env의 TOSS_LOGIN_DECRYPTION_KEY. */
    @Value("${app.toss.decryption-key}")
    private String decryptionKey;

    /** 콘솔에 등록된 AAD 값 - 등록 화면에 비어 있었다면 빈 문자열 그대로 둔다. */
    @Value("${app.toss.aad:}")
    private String aad;

    @Override
    public TossTokenResponse exchangeToken(String authorizationCode, TossLoginReferrer referrer) {
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "authorizationCode", authorizationCode,
                    "referrer", referrer.name()
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api-partner/v1/apps-in-toss/user/oauth2/generate-token"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            JsonNode json = send(request);
            return new TossTokenResponse(
                    json.path("accessToken").asText(),
                    json.path("refreshToken").asText(),
                    parseLongSafely(json.path("expiresIn").asText("0"))
            );
        } catch (IOException e) {
            throw new IllegalStateException("토스 토큰 교환 요청을 만드는 데 실패했어요", e);
        }
    }

    @Override
    public TossUserInfo fetchUserInfo(String accessToken) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api-partner/v1/apps-in-toss/user/oauth2/login-me"))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();
        JsonNode json = send(request);
        String userKey = json.path("userKey").asText();
        String encryptedName = json.hasNonNull("name") ? json.path("name").asText() : null;
        String name = (encryptedName != null && !encryptedName.isBlank()) ? decrypt(encryptedName) : null;
        return new TossUserInfo(userKey, name);
    }

    private JsonNode send(HttpRequest request) {
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                log.warn("토스 API 호출 실패 - status={}, body={}", response.statusCode(), response.body());
                throw new IllegalStateException("토스 API 호출이 실패했어요 (HTTP " + response.statusCode() + ")");
            }
            return objectMapper.readTree(response.body());
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("토스 API 호출 중 오류가 발생했어요", e);
        }
    }

    private long parseLongSafely(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private String decrypt(String base64Encrypted) {
        try {
            byte[] decoded = Base64.getDecoder().decode(base64Encrypted);
            byte[] iv = new byte[GCM_IV_LENGTH];
            System.arraycopy(decoded, 0, iv, 0, GCM_IV_LENGTH);

            SecretKeySpec key = new SecretKeySpec(Base64.getDecoder().decode(decryptionKey), "AES");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            if (aad != null && !aad.isEmpty()) {
                cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            }
            byte[] plain = cipher.doFinal(decoded, GCM_IV_LENGTH, decoded.length - GCM_IV_LENGTH);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.warn("토스 사용자 정보 복호화 실패 - 이름 없이 진행해요", e);
            return null;
        }
    }
}
