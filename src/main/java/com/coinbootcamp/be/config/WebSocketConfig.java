package com.coinbootcamp.be.config;

import com.coinbootcamp.be.websocket.PriceBroadcastHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final PriceBroadcastHandler priceBroadcastHandler;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(priceBroadcastHandler, "/ws/prices")
                .setAllowedOriginPatterns(CorsOrigins.DEFAULT_PATTERNS);
    }
}
