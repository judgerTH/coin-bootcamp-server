package com.coinbootcamp.be.websocket;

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
 */
@Component
public class PriceBroadcastHandler extends TextWebSocketHandler {

    private final Set<WebSocketSession> sessions = new CopyOnWriteArraySet<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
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
}
