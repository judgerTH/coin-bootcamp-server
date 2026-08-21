# Coin Bootcamp - Backend

실시간 코인 모의투자 미니앱의 백엔드예요. Spring Boot + WebSocket 팬아웃 구조로,
업비트 공개 WebSocket에는 서버당 딱 1개의 연결만 유지하고, 그 결과를 접속한 모든 클라이언트에 뿌려줘요.

## 아키텍처 한 줄 요약

```
클라이언트 N명 --(WS)--> 이 서버 --(WS 1개)--> 업비트
                              └--(JDBC)--> PostgreSQL (coin-bootcamp-db 전용 컨테이너)
```

DB는 nopojingu-db(MySQL)와 완전히 분리된 별도 PostgreSQL 컨테이너예요. nopojingu는 공모전 심사 전이라
그쪽 인프라는 아예 건드리지 않는 쪽으로 정리했어요.

## 로컬 개발 준비

### 1. DB 컨테이너 만들기 (홈서버에서 직접 실행, 최초 1회)

`~/db/coin-bootcamp/docker-compose.yml`로 PostgreSQL 컨테이너를 새로 띄워요 (`~/db/nopojingu`,
`~/db/mysql`과 같은 위치 규칙). 컨테이너가 최초 기동될 때 `POSTGRES_DB`/`POSTGRES_USER`/`POSTGRES_PASSWORD`
환경변수로 DB와 계정이 자동으로 만들어지기 때문에, 사람이 따로 `CREATE DATABASE`를 실행할 필요가 없어요.
`docs/schema.sql`은 테이블만 만들면 돼요.

컨테이너가 뜬 다음, `docs/schema.sql`을 한 번 실행해서 테이블을 만드세요.

```bash
scp Coin-BootCamp-BE/docs/schema.sql <SSH 계정>@<홈서버 IP>:~/coin_bootcamp_schema.sql
ssh -p <SSH 포트> <SSH 계정>@<홈서버 IP>
docker exec -i coin-bootcamp-db psql -U coin_bootcamp_app -d coin_bootcamp < ~/coin_bootcamp_schema.sql
```

확인:

```bash
docker exec -it coin-bootcamp-db psql -U coin_bootcamp_app -d coin_bootcamp -c '\dt'
```

### 2. 환경변수 설정 (로컬 개발)

로컬 실행 시 아래 값을 환경변수 또는 IDE의 Run Configuration에 설정하세요.
(`application.yml`은 전부 `${VAR:기본값}` 형태라 코드에 비밀번호가 남지 않아요.)

| 변수 | 설명 | 값 |
|---|---|---|
| `DB_HOST` | SSH 터널을 연 로컬 주소 | `127.0.0.1` |
| `DB_PORT` | 터널로 포워딩한 로컬 포트 | `5432` |
| `DB_NAME` | DB 이름 | `coin_bootcamp` |
| `DB_USERNAME` | 전용 계정 | `coin_bootcamp_app` |
| `DB_PASSWORD` | `~/db/coin-bootcamp/docker-compose.yml`에서 설정한 비밀번호 | |

**접속 방식: SSH 터널** (nopojingu 프로젝트 때 쓰던 것과 같은 패턴, 포트만 PostgreSQL 기본 포트로).

```bash
ssh -L 5432:localhost:5432 <SSH 계정>@<홈서버 IP> -p <SSH 포트>
```

터널을 켜둔 상태에서만 로컬 `./gradlew bootRun`이 DB에 붙을 수 있어요.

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
INSERT INTO wallets (user_id, krw_balance, updated_at) VALUES (currval('users_id_seq'), 10000000, NOW());
```

```bash
curl -X POST http://localhost:8080/api/orders/market \
  -H "Content-Type: application/json" -H "X-User-Id: 1" \
  -d '{"market":"KRW-BTC","side":"BUY","quantity":0.001}'
```

## 앱인토스 배포 구조 (중요)

앱인토스는 **프론트엔드를 자체 호스팅**해요 — FE는 `.ait` 번들로 빌드해서 앱인토스 콘솔에 올리고
심사를 통과하면 `*.apps.tossmini.com`(SDK 1~2.x) 또는 `*.web.tossmini.com`(SDK 3.x) 같은
토스 도메인에서 서빙돼요. 우리가 FE용 도메인을 따로 붙일 필요가 없어요.

반면 **백엔드는 우리가 직접 공인 도메인 + HTTPS로 공개**해야 해요. 토스가 호스팅하는 프론트(위 도메인)가
브라우저에서 이 서버를 호출하는 구조라, 서버가 인터넷에 열려 있어야 하고 CORS로 그 오리진들을 허용해야 해요.
`src/main/java/.../config/WebConfig.java`, `WebSocketConfig.java`, `CorsOrigins.java`에서
`*.apps.tossmini.com` / `*.web.tossmini.com` / `*.private-apps.tossmini.com` / `*.private-web.tossmini.com`
을 기본으로 허용해뒀어요. 추가로 허용할 오리진이 있으면 `.env`의 `CORS_ALLOWED_ORIGINS`에 콤마로 추가.

이 서버(coin-bootcamp-be, 4003 포트)는 `coinbootcamp-api.readworld.co.kr` 도메인으로
nginx 리버스프록시 + certbot HTTPS를 붙여서 공개해요 (readworld 서비스 종료로 비게 된 도메인 재사용).

## 배포 (운영 서버 자동배포)

`main` 브랜치에 push되면 GitHub Actions(`.github/workflows/deploy.yml`)가 자동으로 홈서버에
배포해요. nopojingu-be-api와 완전히 동일한 방식이에요: Actions가 SSH(비밀번호)로 서버에 접속해서
`git pull` + `docker compose up -d --build`만 실행하고, 실제 빌드는 서버에서 일어나요.

**서버 폴더 구조** (nopojingu와 같은 규칙)

```
~/coin-bootcamp/
  coin-bootcamp-be/   <- 이 레포 git clone
  coin-bootcamp-fe/
~/db/coin-bootcamp/   <- DB 컨테이너 (앱 레포와 별도 관리)
```

**최초 1회 서버 세팅** (이후로는 push만 하면 자동)

```bash
mkdir -p ~/coin-bootcamp
cd ~/coin-bootcamp
git clone https://github.com/Coin-BootCamp/Coin-BootCamp-BE.git coin-bootcamp-be
cd coin-bootcamp-be
cp .env.example .env
vi .env   # 실제 DB 비밀번호 등 채워넣기
docker network create coin-bootcamp-net   # 아직 없다면 (DB 컨테이너 쪽에서 먼저 만들었다면 생략)
```

**GitHub Actions Secrets** (레포 Settings → Secrets and variables → Actions에 등록)

| 이름 | 값 |
|---|---|
| `SERVER_HOST` | `<홈서버 IP>` |
| `SERVER_USER` | (SSH 계정) |
| `SERVER_PASSWORD` | (홈서버 SSH 비밀번호) |
| `SERVER_PORT` | (SSH 포트) |

## 지금까지 만들어진 것 / 아직 안 만들어진 것

**만들어짐**
- 업비트 WS 클라이언트 (재연결 백오프 포함)
- 클라이언트 WS 팬아웃 핸들러 (`/ws/prices`)
- 시장가 매수/매도, 예약(지정가) 매수/매도 + 틱마다 자동 체결
- 잔고/보유수량 동시성 처리 (비관적 락)
- 포트폴리오/거래내역 조회 API
- Dockerfile / docker-compose.yml / GitHub Actions 자동배포

**아직 안 만들어짐 (다음 단계)**
- 토스 로그인 연동 (지금은 `X-User-Id` 헤더로 임시 식별)
- 랭킹 배치(일간/주간/월간 스냅샷 적재) 및 랭킹 조회 API
- 앱인토스 광고 SDK 연동, 보상형 광고 → 게임머니 충전 API
- Analytics 이벤트 연동은 프론트엔드 쪽에서 SDK로 처리

## 메모리 운영 메모 (홈서버)

- 배포 시 `--memory=512m` 등 Docker 메모리 상한 + `-Xmx384m` 힙 제한을 꼭 설정하세요.
- `application.yml`의 `spring.datasource.hikari.maximum-pool-size`는 기본 5로 낮춰뒀어요.
