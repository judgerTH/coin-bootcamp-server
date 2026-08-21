# Coin Bootcamp - Backend

실시간 코인 모의투자 미니앱의 백엔드예요. Spring Boot + WebSocket 팬아웃 구조로,
업비트 공개 WebSocket에는 서버당 딱 1개의 연결만 유지하고, 그 결과를 접속한 모든 클라이언트에 뿌려줘요.

## 아키텍처 한 줄 요약

```
클라이언트 N명 --(WS)--> 이 서버 --(WS 1개)--> 업비트
                              └--(JDBC)--> MySQL (기존 인스턴스, coin_bootcamp 스키마)
```

## 로컬 개발 준비

### 1. DB 스키마 만들기 (홈서버에서 직접 실행)

Claude는 홈서버(jade-server)에 직접 접근할 권한이 없어서, 아래 SQL을 **직접** 실행해주셔야 해요.
`docs/schema.sql` 내용을 nopojingu-db(기존 MySQL 컨테이너)에 접속해서 실행하세요.

```bash
# 예시 - 실제 컨테이너 이름/포트에 맞게 수정
mysql -h 127.0.0.1 -P 3308 -u root -p < docs/schema.sql
```

`CHANGE_ME_STRONG_PASSWORD` 부분은 실제 비밀번호로 바꿔서 실행해주세요.

### 2. 환경변수 설정

로컬 실행 시 아래 값을 환경변수 또는 IDE의 Run Configuration에 설정하세요.
(`application.yml`은 전부 `${VAR:기본값}` 형태라 코드에 비밀번호가 남지 않아요.)

| 변수 | 설명 | 예시 |
|---|---|---|
| `DB_HOST` | 홈서버 접속 주소 | 같은 LAN이면 `<홈서버 LAN IP>`, 원격이면 VPN/터널 주소 |
| `DB_PORT` | MySQL 포트 | nopojingu-db 기준 `3308` |
| `DB_USERNAME` | `coin_bootcamp_app` | schema.sql에서 만든 계정 |
| `DB_PASSWORD` | 위에서 설정한 비밀번호 | |

> DB_HOST는 개발 PC가 홈서버와 같은 네트워크에 있는지에 따라 달라져요.
> 같은 공유기 아래(LAN)라면 `<홈서버 LAN IP>`를 그대로 쓰면 되고, 외부망에서 개발한다면
> 포트포워딩/VPN(Tailscale 등)/SSH 터널 중 쓰고 계신 방식의 주소를 넣어주세요.

### 3. 실행

```bash
./gradlew bootRun
```

정상 기동되면 `GET http://localhost:8080/api/health` 로 확인.

### 4. 빠른 동작 확인 (curl)

```bash
# 시세 스냅샷 (기동 후 몇 초 있다가 호출 — 업비트 연결/구독에 약간 시간 걸림)
curl http://localhost:8080/api/markets/ticker

# 실시간 시세 구독 (websocat 등 CLI 툴 필요)
websocat ws://localhost:8080/ws/prices
```

테스트용 유저는 아직 로그인 연동 전이라, DB에 직접 유저/지갑 로우를 넣고
`X-User-Id` 헤더로 테스트하세요.

```sql
INSERT INTO users (toss_user_key, nickname, created_at) VALUES ('test-user-1', '테스터', NOW());
INSERT INTO wallets (user_id, krw_balance, updated_at) VALUES (LAST_INSERT_ID(), 10000000, NOW());
```

```bash
curl -X POST http://localhost:8080/api/orders/market \
  -H "Content-Type: application/json" -H "X-User-Id: 1" \
  -d '{"market":"KRW-BTC","side":"BUY","quantity":0.001}'
```

## 지금까지 만들어진 것 / 아직 안 만들어진 것

**만들어짐**
- 업비트 WS 클라이언트 (재연결 백오프 포함)
- 클라이언트 WS 팬아웃 핸들러 (`/ws/prices`)
- 시장가 매수/매도, 예약(지정가) 매수/매도 + 틱마다 자동 체결
- 잔고/보유수량 동시성 처리 (비관적 락)
- 포트폴리오/거래내역 조회 API

**아직 안 만들어짐 (다음 단계)**
- 토스 로그인 연동 (지금은 `X-User-Id` 헤더로 임시 식별)
- 랭킹 배치(일간/주간/월간 스냅샷 적재) 및 랭킹 조회 API
- 앱인토스 광고 SDK 연동, 보상형 광고 → 게임머니 충전 API
- Analytics 이벤트 연동은 프론트엔드 쪽에서 SDK로 처리

## 메모리 운영 메모 (홈서버)

- 배포 시 `--memory=512m` 등 Docker 메모리 상한 + `-Xmx384m` 힙 제한을 꼭 설정하세요.
- `application.yml`의 `spring.datasource.hikari.maximum-pool-size`는 기본 5로 낮춰뒀어요.
  같은 MySQL 인스턴스를 쓰는 nopojingu/shortify 커넥션을 잠식하지 않도록 유지하세요.
