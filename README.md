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

**기존 `nopojingu-db` 컨테이너를 그대로 재사용해요. 새 컨테이너를 띄우지 않고, 그 안에 `coin_bootcamp`라는
별도 스키마(=별도 DB)와 전용 계정을 하나 더 만드는 방식이라 기존 `nopojingu` DB에는 전혀 영향이 없어요.**

- MySQL에서 database(스키마)는 서로 완전히 분리된 네임스페이스예요. 실제 파일도 `/var/lib/mysql/nopojingu/`와
  `/var/lib/mysql/coin_bootcamp/`처럼 데이터 디렉터리가 갈라져서, 한쪽 테이블/데이터를 건드릴 방법이 없어요.
- `docs/schema.sql`은 `coin_bootcamp` DB와 `coin_bootcamp_app` 계정을 새로 만들고, 그 계정 권한도
  `GRANT ... ON coin_bootcamp.*` 로 **coin_bootcamp DB에만** 한정해요. `nopojingu`/`jingu` 계정 쪽은 SQL에서
  아예 언급도 안 해요.
- `docker-compose.yml`은 손댈 필요 없어요 (`MYSQL_DATABASE` 같은 초기화 변수는 컨테이너 최초 기동 때만
  적용되고, 지금은 이미 데이터가 있는 상태라 다시 안 돌아요). 컨테이너 재시작도 필요 없이, 떠 있는 채로
  SQL만 실행하면 돼요.
- 유일하게 "영향"이라고 할 만한 건 **같은 컨테이너의 CPU/메모리/디스크를 나눠 쓴다**는 점이에요 — 이건
  이미 감안해서 커넥션 풀(`hikari.maximum-pool-size=5`)을 낮춰뒀어요 (아래 "메모리 운영 메모" 참고).

실행 방법 (jade-server에 SSH로 접속한 상태에서):

```bash
# 1) 로컬 PC에서 schema.sql을 서버로 복사
scp Coin-BootCamp-BE/docs/schema.sql <SSH 계정>@<홈서버 IP>:~/coin_bootcamp_schema.sql

# 2) 서버 접속
ssh -p <SSH 포트> <SSH 계정>@<홈서버 IP>

# 3) 컨테이너 안 mysql에 root로 접속해서 그대로 실행 (컨테이너 재시작 없음)
#    root 비밀번호는 ~/db/nopojingu/docker-compose.yml의 MYSQL_ROOT_PASSWORD 값이에요.
docker exec -i nopojingu-db mysql -uroot -p < ~/coin_bootcamp_schema.sql
```

실행 전에 `docs/schema.sql`의 `CHANGE_ME_STRONG_PASSWORD`를 실제 비밀번호로 바꿔주세요.
(비밀번호를 명령줄에 노출하고 싶지 않으면 `-p` 뒤에 바로 붙이지 말고, 위처럼 프롬프트에서 입력하세요.)

다 만든 뒤 확인:

```bash
docker exec -it nopojingu-db mysql -uroot -p -e "SHOW DATABASES; SELECT user,host FROM mysql.user;"
```

`coin_bootcamp`와 `coin_bootcamp_app`이 `nopojingu`/`jingu` 옆에 나란히 보이면 정상이에요.

### 2. 환경변수 설정

로컬 실행 시 아래 값을 환경변수 또는 IDE의 Run Configuration에 설정하세요.
(`application.yml`은 전부 `${VAR:기본값}` 형태라 코드에 비밀번호가 남지 않아요.)

| 변수 | 설명 | 값 |
|---|---|---|
| `DB_HOST` | SSH 터널을 연 로컬 주소 | `127.0.0.1` |
| `DB_PORT` | 터널로 포워딩한 로컬 포트 | `3308` |
| `DB_NAME` | 스키마 이름 | `coin_bootcamp` |
| `DB_USERNAME` | 위에서 만든 전용 계정 | `coin_bootcamp_app` |
| `DB_PASSWORD` | schema.sql에서 설정한 비밀번호 | |

**접속 방식: SSH 터널** (nopojingu 프로젝트 때 쓰던 것과 완전히 같은 패턴이에요). 개발 PC에서 아래
명령으로 터널을 열어두고, 그 상태에서 `./gradlew bootRun`을 실행하세요.

```bash
ssh -L 3308:localhost:3308 <SSH 계정>@<홈서버 IP> -p <SSH 포트>
```

nopojingu 백엔드가 로컬에서 `jdbc:mysql://localhost:3308/app`로 붙던 것과 같은 터널이에요 — 로컬 3308
포트가 서버의 3308 포트(= `nopojingu-db` 컨테이너의 3306)로 그대로 연결돼요. 우리 앱은 같은 터널의 같은
포트를 쓰되 `DB_NAME`만 `coin_bootcamp`로 다르게 붙는 거라, nopojingu 앱과 동시에 떠 있어도 서로
안 부딪혀요. 터널을 꺼두면 로컬 앱이 DB에 못 붙으니, 개발할 때는 터널을 계속 켜두세요.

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
