-- 코인부트캠프 DB 스키마 (PostgreSQL)
-- coin-bootcamp 전용 컨테이너(coin-bootcamp-db)를 새로 띄우고 여기에 접속해서 실행하세요.
-- DB/계정 자체는 컨테이너의 POSTGRES_DB / POSTGRES_USER / POSTGRES_PASSWORD 환경변수로
-- 최초 기동 시 자동 생성되니, 이 파일은 테이블만 만들면 돼요.
-- Claude는 홈서버에 직접 접근할 수 없어서, 아래 SQL을 직접 실행해주셔야 해요.

CREATE TABLE IF NOT EXISTS users (
  id              BIGSERIAL PRIMARY KEY,
  toss_user_key   VARCHAR(100) NOT NULL UNIQUE,
  nickname        VARCHAR(50),
  created_at      TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS wallets (
  user_id      BIGINT PRIMARY KEY,
  krw_balance  DECIMAL(20,4) NOT NULL,
  updated_at   TIMESTAMP NOT NULL,
  CONSTRAINT fk_wallets_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS holdings (
  user_id    BIGINT NOT NULL,
  market     VARCHAR(20) NOT NULL,
  quantity   DECIMAL(24,8) NOT NULL DEFAULT 0,
  avg_price  DECIMAL(20,4) NOT NULL DEFAULT 0,
  PRIMARY KEY (user_id, market),
  CONSTRAINT fk_holdings_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS trades (
  id           BIGSERIAL PRIMARY KEY,
  user_id      BIGINT NOT NULL,
  market       VARCHAR(20) NOT NULL,
  side         VARCHAR(10) NOT NULL,   -- BUY | SELL
  quantity     DECIMAL(24,8) NOT NULL,
  price        DECIMAL(20,4) NOT NULL,
  source       VARCHAR(10) NOT NULL,   -- MARKET | LIMIT
  executed_at  TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_trades_user ON trades (user_id, executed_at);

CREATE TABLE IF NOT EXISTS pending_orders (
  id            BIGSERIAL PRIMARY KEY,
  user_id       BIGINT NOT NULL,
  market        VARCHAR(20) NOT NULL,
  side          VARCHAR(10) NOT NULL,  -- BUY | SELL
  target_price  DECIMAL(20,4) NOT NULL,
  quantity      DECIMAL(24,8) NOT NULL,
  status        VARCHAR(10) NOT NULL,  -- PENDING | EXECUTED | CANCELED
  created_at    TIMESTAMP NOT NULL,
  executed_at   TIMESTAMP NULL
);
CREATE INDEX IF NOT EXISTS idx_pending_market_status ON pending_orders (market, status);

CREATE TABLE IF NOT EXISTS ranking_snapshots (
  id            BIGSERIAL PRIMARY KEY,
  user_id       BIGINT NOT NULL,
  period        VARCHAR(10) NOT NULL,  -- DAILY | WEEKLY | MONTHLY
  period_start  DATE NOT NULL,
  asset_value   DECIMAL(20,4) NOT NULL,
  created_at    TIMESTAMP NOT NULL,
  CONSTRAINT uq_ranking UNIQUE (user_id, period, period_start)
);

CREATE TABLE IF NOT EXISTS ad_reward_logs (
  id           BIGSERIAL PRIMARY KEY,
  user_id      BIGINT NOT NULL,
  reward_type  VARCHAR(30) NOT NULL,
  krw_granted  DECIMAL(20,4) NOT NULL,
  created_at   TIMESTAMP NOT NULL
);
