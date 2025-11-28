package com.example.demo.controller;

import com.example.demo.dto.BetHistoryResponse;
import com.example.demo.dto.BetResponse;
import com.example.demo.dto.BetStatsResponse;
import com.example.demo.models.Bet;
import com.example.demo.models.User;
import com.example.demo.service.BetService;
import com.example.demo.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/bets")
@RequiredArgsConstructor
public class BetController {

    private final BetService betService;
    private final UserService userService;

    @GetMapping("/history")
    public ResponseEntity<BetHistoryResponse> getBetHistory(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Pageable pageable = PageRequest.of(page, size);
        Page<Bet> bets = betService.getUserBetHistory(user, pageable);

        List<BetResponse> betResponses = bets.getContent().stream()
                .map(BetResponse::fromBet)
                .collect(Collectors.toList());

        BetHistoryResponse response = new BetHistoryResponse(
            betResponses,
            bets.getNumber(),
            bets.getTotalPages(),
            bets.getTotalElements()
        );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/stats")
    public ResponseEntity<BetStatsResponse> getBetStats(
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        return ResponseEntity.ok(betService.getUserStats(user));
    }
}