package com.coinbootcamp.be.auth.toss;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * 실제 토스 서버를 호출하는 구현체 (2026-08-26 실연동, 사업자등록 완료 + 콘솔에서 복호화 키
 * 발급받은 뒤 작성).
 *
 * - 토큰 교환: POST https://apps-in-toss-api.toss.im/api-partner/v1/apps-in-toss/user/oauth2/generate-token
 * - 사용자정보 조회: GET  https://apps-in-toss-api.toss.im/api-partner/v1/apps-in-toss/user/oauth2/login-me
 *   (Authorization: Bearer {accessToken})
 *
 * 위 두 API는 콘솔 > mTLS 인증서 메뉴에서 발급한 클라이언트 인증서로 mTLS 핸드셰이크가 붙어야
 * 호출이 성공한다 (2026-08-26 실기기 콘솔 확인 - 예전엔 문서만 보고 "불필요"로 잘못 판단했었음).
 * 인증서(.crt)/개인키(.key) 파일 경로는 app.toss.mtls-cert-path / mtls-key-path(.env의
 * TOSS_MTLS_CERT_PATH / TOSS_MTLS_KEY_PATH)로 주입받고, 파일 내용 자체는 서버에서만 다루고
 * 이 코드에는 절대 포함하지 않는다.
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

    // @Value 주입 이후(@PostConstruct)에 mTLS 인증서를 실제로 불러와서 초기화한다 -
    // 필드 초기화 시점엔 아직 mtlsCertPath/mtlsKeyPath 값이 없어서 여기서 만들 수 없다.
    private HttpClient httpClient;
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

    /** mTLS 클라이언트 인증서(.crt) 파일 경로. .env의 TOSS_MTLS_CERT_PATH. */
    @Value("${app.toss.mtls-cert-path:}")
    private String mtlsCertPath;

    /** mTLS 클라이언트 개인키(.key) 파일 경로. .env의 TOSS_MTLS_KEY_PATH. */
    @Value("${app.toss.mtls-key-path:}")
    private String mtlsKeyPath;

    @PostConstruct
    private void init() {
        if (mtlsCertPath == null || mtlsCertPath.isBlank() || mtlsKeyPath == null || mtlsKeyPath.isBlank()) {
            log.warn("mTLS 인증서 경로(TOSS_MTLS_CERT_PATH / TOSS_MTLS_KEY_PATH)가 비어 있어요. "
                    + "토스 로그인 API 호출이 mTLS 핸드셰이크 실패로 거부될 수 있어요.");
            this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            return;
        }
        try {
            this.httpClient = buildMtlsHttpClient(mtlsCertPath, mtlsKeyPath);
            log.info("mTLS 인증서를 불러왔어요 (cert={}) - 토스 API 호출에 사용해요.", mtlsCertPath);
        } catch (Exception e) {
            throw new IllegalStateException(
                    "mTLS 인증서를 불러오는 데 실패했어요. 경로를 확인하세요: cert=" + mtlsCertPath
                            + ", key=" + mtlsKeyPath, e);
        }
    }

    private HttpClient buildMtlsHttpClient(String certPath, String keyPath) throws Exception {
        X509Certificate cert;
        try (InputStream in = Files.newInputStream(Path.of(certPath))) {
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            cert = (X509Certificate) cf.generateCertificate(in);
        }
        PrivateKey privateKey = loadPrivateKey(Path.of(keyPath));

        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        keyStore.load(null, null);
        keyStore.setKeyEntry("toss-mtls", privateKey, new char[0], new Certificate[]{cert});

        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, new char[0]);

        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init((KeyStore) null);

        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);

        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .sslContext(sslContext)
                .build();
    }

    /** PKCS#8("BEGIN PRIVATE KEY")와 PKCS#1("BEGIN RSA PRIVATE KEY") PEM을 모두 지원한다. */
    private PrivateKey loadPrivateKey(Path path) throws Exception {
        String pem = Files.readString(path, StandardCharsets.US_ASCII);
        byte[] der;
        if (pem.contains("BEGIN RSA PRIVATE KEY")) {
            der = pkcs1ToPkcs8(extractBase64(pem, "RSA PRIVATE KEY"));
        } else if (pem.contains("BEGIN PRIVATE KEY")) {
            der = extractBase64(pem, "PRIVATE KEY");
        } else {
            throw new IllegalStateException(
                    "지원하지 않는 개인키 PEM 형식이에요 (PKCS#8 'PRIVATE KEY' 또는 PKCS#1 'RSA PRIVATE KEY'만 지원)");
        }
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private byte[] extractBase64(String pem, String label) {
        String beginMarker = "-----BEGIN " + label + "-----";
        String endMarker = "-----END " + label + "-----";
        int start = pem.indexOf(beginMarker);
        int end = pem.indexOf(endMarker);
        if (start < 0 || end < 0) {
            throw new IllegalStateException("PEM에서 " + label + " 블록을 찾을 수 없어요");
        }
        String base64 = pem.substring(start + beginMarker.length(), end).replaceAll("\\s", "");
        return Base64.getDecoder().decode(base64);
    }

    /** PKCS#1(RSAPrivateKey) DER을 PKCS#8(PrivateKeyInfo) DER로 감싼다 - RSA rsaEncryption OID 고정. */
    private byte[] pkcs1ToPkcs8(byte[] pkcs1) {
        byte[] algId = new byte[]{
                0x30, 0x0d, 0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86,
                (byte) 0xf7, 0x0d, 0x01, 0x01, 0x01, 0x05, 0x00
        };
        byte[] version = new byte[]{0x02, 0x01, 0x00};
        byte[] octetString = derWrap(0x04, pkcs1);
        byte[] body = concat(version, algId, octetString);
        return derWrap(0x30, body);
    }

    private byte[] derWrap(int tag, byte[] content) {
        byte[] length = derLength(content.length);
        byte[] result = new byte[1 + length.length + content.length];
        result[0] = (byte) tag;
        System.arraycopy(length, 0, result, 1, length.length);
        System.arraycopy(content, 0, result, 1 + length.length, content.length);
        return result;
    }

    private byte[] derLength(int len) {
        if (len < 0x80) {
            return new byte[]{(byte) len};
        }
        List<Byte> bytes = new ArrayList<>();
        int temp = len;
        while (temp > 0) {
            bytes.add(0, (byte) (temp & 0xFF));
            temp >>= 8;
        }
        byte[] result = new byte[bytes.size() + 1];
        result[0] = (byte) (0x80 | bytes.size());
        for (int i = 0; i < bytes.size(); i++) {
            result[i + 1] = bytes.get(i);
        }
        return result;
    }

    private byte[] concat(byte[]... arrays) {
        int total = 0;
        for (byte[] a : arrays) total += a.length;
        byte[] result = new byte[total];
        int pos = 0;
        for (byte[] a : arrays) {
            System.arraycopy(a, 0, result, pos, a.length);
            pos += a.length;
        }
        return result;
    }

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
            JsonNode json = unwrap(send(request));
            String accessToken = json.path("accessToken").asText();
            if (accessToken.isBlank()) {
                throw new IllegalStateException(
                        "토스 토큰 교환 응답에 accessToken이 없어요 - 응답 형식이 바뀌었을 수 있어요");
            }
            return new TossTokenResponse(
                    accessToken,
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
        JsonNode json = unwrap(send(request));
        String userKey = json.path("userKey").asText();
        if (userKey.isBlank()) {
            // (2026-08-26 수정) 예전엔 여기서 조용히 ""로 넘어가서, 서로 다른 사용자가 전부
            // 같은 toss_user_key("toss-")로 저장되는 심각한 신원 뒤섞임 버그가 있었다.
            // 원인은 실제 토스 응답이 {"resultType":"SUCCESS","success":{...}} 구조로 오는데
            // 이 코드는 최상위에서 바로 필드를 읽고 있었던 것 - unwrap()으로 고쳤고, 혹시
            // 앞으로 또 응답 형식이 바뀌면 조용히 넘어가지 않고 바로 에러를 내도록 한다.
            throw new IllegalStateException(
                    "토스 사용자 식별에 실패했어요 - userKey가 비어 있어요 (응답 형식이 바뀌었을 수 있어요)");
        }
        String encryptedName = json.hasNonNull("name") ? json.path("name").asText() : null;
        String name = (encryptedName != null && !encryptedName.isBlank()) ? decrypt(encryptedName) : null;
        return new TossUserInfo(userKey, name);
    }

    /**
     * 토스 API 응답은 {@code {"resultType":"SUCCESS","success":{...실제 필드...}}} 형태로 온다
     * (2026-08-26, 공식 문서로 확인). "success" 객체가 있으면 그 안쪽을 실제 데이터로 보고,
     * 혹시 없는 옛날/다른 형식이면 최상위 노드를 그대로 쓴다(방어적 fallback).
     */
    private JsonNode unwrap(JsonNode json) {
        JsonNode success = json.path("success");
        return success.isMissingNode() ? json : success;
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
