-- 코인부트캠프 DB 스키마
-- 홈서버(jade-server)의 기존 MySQL 컨테이너(nopojingu-db 등)에 접속해서 실행하세요.
-- Claude는 홈서버에 직접 접근할 수 없어서, 아래 SQL을 직접 실행해주셔야 해요.

CREATE DATABASE IF NOT EXISTS coin_bootcamp
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- 이 앱 전용 계정 (같은 MySQL을 쓰는 nopojingu/shortify와 권한 분리)
CREATE USER IF NOT EXISTS 'coin_bootcamp_app'@'%' IDENTIFIED BY 'CHANGE_ME_STRONG_PASSWORD';
GRANT ALL PRIVILEGES ON coin_bootcamp.* TO 'coin_bootcamp_app'@'%';
FLUSH PRIVILEGES;

USE coin_bootcamp;

CREATE TABLE IF NOT EXISTS users (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  toss_user_key   VARCHAR(100) NOT NULL UNIQUE,
  nickname        VARCHAR(50),
  created_at      DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS wallets (
  user_id      BIGINT PRIMARY KEY,
  krw_balance  DECIMAL(20,4) NOT NULL,
  updated_at   DATETIME NOT NULL,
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
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id      BIGINT NOT NULL,
  market       VARCHAR(20) NOT NULL,
  side         VARCHAR(10) NOT NULL,   -- BUY | SELL
  quantity     DECIMAL(24,8) NOT NULL,
  price        DECIMAL(20,4) NOT NULL,
  source       VARCHAR(10) NOT NULL,   -- MARKET | LIMIT
  executed_at  DATETIME NOT NULL,
  INDEX idx_trades_user (user_id, executed_at)
);

CREATE TABLE IF NOT EXISTS pending_orders (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id       BIGINT NOT NULL,
  market        VARCHAR(20) NOT NULL,
  side          VARCHAR(10) NOT NULL,  -- BUY | SELL
  target_price  DECIMAL(20,4) NOT NULL,
  quantity      DECIMAL(24,8) NOT NULL,
  status        VARCHAR(10) NOT NULL,  -- PENDING | EXECUTED | CANCELED
  created_at    DATETIME NOT NULL,
  executed_at   DATETIME NULL,
  INDEX idx_pending_market_status (market, status)
);

CREATE TABLE IF NOT EXISTS ranking_snapshots (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id       BIGINT NOT NULL,
  period        VARCHAR(10) NOT NULL,  -- DAILY | WEEKLY | MONTHLY
  period_start  DATE NOT NULL,
  asset_value   DECIMAL(20,4) NOT NULL,
  created_at    DATETIME NOT NULL,
  UNIQUE KEY uq_ranking (user_id, period, period_start)
);

CREATE TABLE IF NOT EXISTS ad_reward_logs (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id      BIGINT NOT NULL,
  reward_type  VARCHAR(30) NOT NULL,
  krw_granted  DECIMAL(20,4) NOT NULL,
  created_at   DATETIME NOT NULL
);
