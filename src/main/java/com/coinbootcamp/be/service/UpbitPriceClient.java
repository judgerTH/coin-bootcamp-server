package com.coinbootcamp.be.service;

import com.coinbootcamp.be.dto.PriceTick;
import com.coinbootcamp.be.websocket.PriceBroadcastHandler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 업비트 공개 WebSocket에 접속하는 서버당 단 1개의 연결.
 * 여기서 받은 틱을 PriceCache에 반영하고, PriceBroadcastHandler로 모든 클라이언트에 팬아웃하며,
 * OrderService에 넘겨 예약주문 체결 여부를 검사한다.
 *
 * 연결이 끊기면 지수 백오프로 재연결을 시도한다 — 이 연결이 유일하므로 끊기면 전체 유저가
 * 동시에 시세를 못 받게 된다는 점에 유의.
 *
 * onClose/onError로는 못 잡는 "좀비 연결"(소켓은 열려 있는데 프레임이 안 들어오는 상태 -
 * NAT/프록시 유휴 타임아웃 등으로 발생할 수 있음) 대비로, checkStaleness()가 주기적으로
 * 마지막 수신 시각을 확인해서 오래 멈춰 있으면 강제로 끊고 재연결한다. 실제로 이게 없어서
 * 재연결 콜백이 한 번도 안 불리고 몇 시간째 시세가 멈춰 있던 사고가 있었다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UpbitPriceClient {

    /** 이만큼 틱을 하나도 못 받으면 좀비 연결로 간주한다. 구독 마켓이 수십 개라 정상이면 절대 이렇게 조용할 수 없다. */
    private static final long STALE_THRESHOLD_MS = 60_000;

    @Value("${app.upbit.ws-url}")
    private String wsUrl;

    private final MarketCatalog marketCatalog;
    private final PriceCache priceCache;
    private final PriceBroadcastHandler broadcastHandler;
    private final OrderService orderService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ScheduledExecutorService reconnectExecutor = Executors.newSingleThreadScheduledExecutor();

    private volatile WebSocket webSocket;
    private volatile boolean shuttingDown = false;
    private volatile long lastMessageAtMillis = System.currentTimeMillis();
    private int reconnectAttempt = 0;

    @PostConstruct
    public void start() {
        connect();
    }

    /** 20초마다 좀비 연결 여부를 확인한다. */
    @Scheduled(fixedDelay = 20_000)
    public void checkStaleness() {
        if (shuttingDown || webSocket == null) return; // webSocket == null이면 이미 재연결 대기 중

        long idleMs = System.currentTimeMillis() - lastMessageAtMillis;
        if (idleMs < STALE_THRESHOLD_MS) return;

        log.warn("업비트 WS가 {}ms 동안 틱을 못 받음 - 좀비 연결로 보고 강제 재연결한다", idleMs);
        WebSocket zombie = this.webSocket;
        this.webSocket = null;
        reconnectAttempt = 0;
        try {
            zombie.abort();
        } catch (Exception e) {
            log.warn("좀비 웹소켓 정리 실패: {}", e.getMessage());
        }
        lastMessageAtMillis = System.currentTimeMillis();
        connect();
    }

    @PreDestroy
    public void stop() {
        shuttingDown = true;
        reconnectExecutor.shutdownNow();
        if (webSocket != null) {
            webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "shutdown");
        }
    }

    private void connect() {
        try {
            // 구독 종목은 MarketCatalog가 기동 시 업비트에서 받아온 목록을 그대로 쓴다.
            List<String> markets = marketCatalog.codes();
            String subscribePayload = buildSubscribePayload(markets);

            httpClient.newWebSocketBuilder()
                    .buildAsync(URI.create(wsUrl), new UpbitListener())
                    .thenAccept(ws -> {
                        this.webSocket = ws;
                        this.reconnectAttempt = 0;
                        this.lastMessageAtMillis = System.currentTimeMillis();
                        ws.sendText(subscribePayload, true);
                        log.info("업비트 WS 연결 성공. 구독 마켓 {}개", markets.size());
                    })
                    .exceptionally(ex -> {
                        log.warn("업비트 WS 연결 실패: {}", ex.getMessage());
                        scheduleReconnect();
                        return null;
                    });
        } catch (Exception e) {
            // buildSubscribePayload 등 비동기 체인에 들어가기도 전에 터지면 위 exceptionally가 못 잡는다 -
            // 여기서 안 잡으면 재연결 루프 자체가 조용히(로그도 없이) 죽어버리니 반드시 여기서 재시도를 예약한다.
            log.warn("업비트 WS 연결 시도 중 예외 발생: {}", e.getMessage());
            scheduleReconnect();
        }
    }

    private void scheduleReconnect() {
        if (shuttingDown) return;
        reconnectAttempt++;
        long delaySeconds = Math.min(30, (long) Math.pow(2, Math.min(reconnectAttempt, 5)));
        log.info("{}초 후 업비트 WS 재연결 시도 (#{})", delaySeconds, reconnectAttempt);
        reconnectExecutor.schedule(this::connect, delaySeconds, TimeUnit.SECONDS);
    }

    private String buildSubscribePayload(List<String> markets) {
        try {
            var ticket = objectMapper.createObjectNode().put("ticket", "coin-bootcamp-" + UUID.randomUUID());
            var typeNode = objectMapper.createObjectNode().put("type", "ticker");
            var codesArray = typeNode.putArray("codes");
            for (String m : markets) codesArray.add(m.trim());
            var formatNode = objectMapper.createObjectNode().put("format", "DEFAULT");
            var arr = objectMapper.createArrayNode().add(ticket).add(typeNode).add(formatNode);
            return objectMapper.writeValueAsString(arr);
        } catch (Exception e) {
            throw new IllegalStateException("구독 payload 생성 실패", e);
        }
    }

    private void handleMessage(String json) {
        try {
            JsonNode node = objectMapper.readTree(json);
            String market = node.path("code").asText(null);
            if (market == null) return;

            PriceTick tick = new PriceTick(
                    market,
                    new BigDecimal(node.path("trade_price").asText()),
                    new BigDecimal(node.path("prev_closing_price").asText(node.path("opening_price").asText("0"))),
                    new BigDecimal(node.path("signed_change_rate").asText("0")),
                    node.path("change").asText("EVEN"),
                    node.path("trade_timestamp").asLong(System.currentTimeMillis()),
                    new BigDecimal(node.path("acc_trade_price_24h").asText("0"))
            );

            priceCache.update(tick);
            broadcastHandler.broadcast(json);
            orderService.checkAndExecutePendingOrders(tick);
        } catch (Exception e) {
            log.warn("업비트 메시지 처리 실패: {}", e.getMessage());
        }
    }

    /** 업비트는 프레임을 binary로 보내므로 accumulate 후 UTF-8로 디코딩한다. */
    private class UpbitListener implements WebSocket.Listener {
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
            lastMessageAtMillis = System.currentTimeMillis(); // 파싱 성공 여부와 무관하게 "연결이 살아있다"는 증거
            buffer.append(StandardCharsets.UTF_8.decode(data));
            webSocket.request(1);
            if (last) {
                String message = buffer.toString();
                buffer.setLength(0);
                handleMessage(message);
            }
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            lastMessageAtMillis = System.currentTimeMillis();
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            log.warn("업비트 WS 연결 종료: {} {}", statusCode, reason);
            // null로 비워둬야 checkStaleness()가 "이미 재연결 대기 중"으로 보고 중복으로 안 끼어든다.
            UpbitPriceClient.this.webSocket = null;
            scheduleReconnect();
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            log.warn("업비트 WS 오류: {}", error.getMessage());
            UpbitPriceClient.this.webSocket = null;
            scheduleReconnect();
        }
    }
}
