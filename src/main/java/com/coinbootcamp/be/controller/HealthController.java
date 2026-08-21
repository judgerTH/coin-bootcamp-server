package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.websocket.PriceBroadcastHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final PriceBroadcastHandler broadcastHandler;

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "OK",
                "connectedClients", broadcastHandler.connectedCount()
        );
    }
}
