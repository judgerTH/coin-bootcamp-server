package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.auth.AuthenticatedUser;
import com.coinbootcamp.be.auth.CurrentUser;
import com.coinbootcamp.be.domain.RankingSnapshot;
import com.coinbootcamp.be.dto.RankingEntryDto;
import com.coinbootcamp.be.dto.RankingResponse;
import com.coinbootcamp.be.service.RankingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ranking")
@RequiredArgsConstructor
public class RankingController {

    private final RankingService rankingService;

    @GetMapping
    public ResponseEntity<RankingResponse> ranking(
            @CurrentUser AuthenticatedUser caller,
            @RequestParam(defaultValue = "DAILY") RankingSnapshot.Period period
    ) {
        List<RankingEntryDto> entries = rankingService.ranking(period);
        return ResponseEntity.ok(new RankingResponse(entries, caller.id()));
    }
}
