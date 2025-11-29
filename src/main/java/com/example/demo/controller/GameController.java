package com.example.demo.controller;

import com.example.demo.dto.BetResponse;
import com.example.demo.dto.GameStateMessage;
import com.example.demo.dto.PlaceBetRequest;
import com.example.demo.models.Bet;
import com.example.demo.models.Game;
import com.example.demo.models.User;
import com.example.demo.repository.GameRepository;
import com.example.demo.service.BetService;
import com.example.demo.service.GameLoopService;
import com.example.demo.service.UserService;
import com.example.demo.utils.GameStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/game")
@RequiredArgsConstructor
public class GameController {

    private final GameLoopService gameLoopService;
    private final BetService betService;
    private final UserService userService;
    private final GameRepository gameRepository;

    @Data
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class GameResponse {
        private Long id;
        private GameStatus status;
        private Integer winningNumber;
        private String winningColor;
        private String resultHash;
        private String resultKey;
        private LocalDateTime createdAt;

        public static GameResponse fromGame(Game game, boolean revealResult) {
            GameResponse response = new GameResponse(
                game.getId(),
                game.getStatus(),
                null,
                null,
                game.getResultHash(),
                null,
                game.getCreatedAt()
            );

            if (revealResult && (game.getStatus() == GameStatus.FINISHED ||
                game.getStatus() == GameStatus.SETTLED ||
                game.getStatus() == GameStatus.CANCELLED)) {
                response.setWinningNumber(game.getWinningNumber());
                response.setWinningColor(game.getWinningColor() != null ? game.getWinningColor().toString() : null);
                response.setResultKey(game.getResultKey());
            }

            return response;
        }
    }

    @GetMapping("/current")
    public ResponseEntity<GameStateMessage> getCurrentGame() {
        GameStateMessage state = gameLoopService.getCurrentGameState();
        if (state == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(state);
    }

    @PostMapping("/bet")
    public ResponseEntity<BetResponse> placeBet(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody PlaceBetRequest request) {

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Game currentGame = gameLoopService.getCurrentGame();
        if (currentGame == null) {
            throw new IllegalStateException("No active game");
        }

        Bet bet = betService.placeBet(user, currentGame, request);
        return ResponseEntity.ok(BetResponse.fromBet(bet));
    }

    @DeleteMapping("/bet/{betId}")
    public ResponseEntity<BetResponse> cancelBet(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long betId) {

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Game currentGame = gameLoopService.getCurrentGame();

        Bet cancelledBet = betService.cancelBet(user, betId, currentGame);
        return ResponseEntity.ok(BetResponse.fromBet(cancelledBet));
    }

    @GetMapping("/bets")
    public ResponseEntity<List<BetResponse>> getCurrentGameBets(
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Game currentGame = gameLoopService.getCurrentGame();
        if (currentGame == null) {
            return ResponseEntity.ok(List.of());
        }

        List<BetResponse> bets = betService.getUserBetsForGame(user, currentGame).stream()
                .map(BetResponse::fromBet)
                .collect(Collectors.toList());

        return ResponseEntity.ok(bets);
    }

    @GetMapping("/history")
    public ResponseEntity<List<GameResponse>> getGameHistory(
            @RequestParam(defaultValue = "20") int limit) {

        List<Game> games = gameRepository.findByStatusInOrderByCreatedAtDesc(
            List.of(GameStatus.FINISHED, GameStatus.SETTLED),
            PageRequest.of(0, limit)
        );

        List<GameResponse> response = games.stream()
                .map(g -> GameResponse.fromGame(g, true))
                .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }
}