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
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UpbitPriceClient {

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
    private int reconnectAttempt = 0;

    @PostConstruct
    public void start() {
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
        // 구독 종목은 MarketCatalog가 기동 시 업비트에서 받아온 목록을 그대로 쓴다.
        List<String> markets = marketCatalog.codes();
        String subscribePayload = buildSubscribePayload(markets);

        httpClient.newWebSocketBuilder()
                .buildAsync(URI.create(wsUrl), new UpbitListener())
                .thenAccept(ws -> {
                    this.webSocket = ws;
                    this.reconnectAttempt = 0;
                    ws.sendText(subscribePayload, true);
                    log.info("업비트 WS 연결 성공. 구독 마켓 {}개", markets.size());
                })
                .exceptionally(ex -> {
                    log.warn("업비트 WS 연결 실패: {}", ex.getMessage());
                    scheduleReconnect();
                    return null;
                });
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
                    new BigDecimal(node.path("acc_trade_volume_24h").asText("0"))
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
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            log.warn("업비트 WS 연결 종료: {} {}", statusCode, reason);
            scheduleReconnect();
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            log.warn("업비트 WS 오류: {}", error.getMessage());
            scheduleReconnect();
        }
    }
}
