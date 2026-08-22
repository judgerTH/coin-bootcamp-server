package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.dto.HealthDto;
import com.coinbootcamp.be.websocket.PriceBroadcastHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final PriceBroadcastHandler broadcastHandler;

    @GetMapping("/api/health")
    public ResponseEntity<HealthDto> health() {
        return ResponseEntity.ok(new HealthDto("OK", broadcastHandler.connectedCount()));
    }
}
