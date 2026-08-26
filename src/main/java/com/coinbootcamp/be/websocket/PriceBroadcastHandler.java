package com.coinbootcamp.be.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * 클라이언트(최대 수백~수천 개) WS 세션을 들고 있다가, 업비트에서 받은 틱을 그대로 팬아웃한다.
 * 업비트로 나가는 연결은 UpbitPriceClient 단 1개뿐이며, 여기서는 그 결과를 다수에게 뿌리기만 한다.
 *
 * open/close/error를 INFO로 로깅한다 (2026-08-24, 앱인토스 심사 관측성 강화) — 심사 중
 * WS가 반복적으로 재연결됐는지를 서버 쪽에서 직접 확인하기 위함.
 */
@Slf4j
@Component
public class PriceBroadcastHandler extends TextWebSocketHandler {

    private final Set<WebSocketSession> sessions = new CopyOnWriteArraySet<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
        log.info(
                "[WS] open id={} ip={} ua=\"{}\" total={}",
                session.getId(),
                resolveClientIp(session),
                session.getHandshakeHeaders().getFirst("User-Agent"),
                sessions.size()
        );
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
        log.info(
                "[WS] close id={} ip={} code={} reason=\"{}\" total={}",
                session.getId(),
                resolveClientIp(session),
                status.getCode(),
                status.getReason(),
                sessions.size()
        );
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.info(
                "[WS] error id={} ip={} total={} msg={}",
                session.getId(),
                resolveClientIp(session),
                sessions.size(),
                exception.getMessage()
        );
    }

    public void broadcast(String json) {
        TextMessage message = new TextMessage(json);
        for (WebSocketSession session : sessions) {
            try {
                if (session.isOpen()) {
                    session.sendMessage(message);
                }
            } catch (IOException e) {
                // 개별 세션 전송 실패는 무시하고 다음 세션으로 — 한 명 끊겼다고 전체가 멈추면 안 됨
            }
        }
    }

    public int connectedCount() {
        return sessions.size();
    }

    private String resolveClientIp(WebSocketSession session) {
        String forwardedFor = session.getHandshakeHeaders().getFirst("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            // nginx가 X-Forwarded-For에 원 클라이언트 IP를 첫 번째로 붙여준다.
            return forwardedFor.split(",")[0].trim();
        }
        return session.getRemoteAddress() != null ? session.getRemoteAddress().toString() : "unknown";
    }
}
