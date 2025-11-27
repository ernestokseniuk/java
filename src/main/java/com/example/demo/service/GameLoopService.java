package com.example.demo.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.config.GameConfig;
import com.example.demo.controller.GameWebSocketController;
import com.example.demo.dto.GameStateMessage;
import com.example.demo.models.Game;
import com.example.demo.repository.GameRepository;
import com.example.demo.utils.GameStatus;
import com.example.demo.utils.RouletteColor;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class GameLoopService {

    private final GameRepository gameRepository;
    private final GameWebSocketController wsController;
    private final BetService betService;
    private final GameConfig gameConfig;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> countdownTask;

    private Game currentGame;
    private final AtomicInteger remainingSeconds = new AtomicInteger(0);

    private static final int[] RED_NUMBERS = {1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36};

    @EventListener(ApplicationReadyEvent.class)
    public void init() {
        log.info("Initializing Game Loop Service...");
        scheduler.schedule(this::startNewGame, 3, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void shutdown() {
        log.info("Shutting down Game Loop Service...");
        if (countdownTask != null) {
            countdownTask.cancel(true);
        }
        scheduler.shutdown();
    }

    @Transactional
    public void startNewGame() {
        try {
            currentGame = createNewGame();
            currentGame = gameRepository.save(currentGame);
            log.info("Created new game ID: {} - Hash: {}", currentGame.getId(), currentGame.getResultHash());

            transitionTo(GameStatus.BETTING_OPEN, gameConfig.getPhase().getBetting());
        } catch (Exception e) {
            log.error("Error starting new game", e);
            scheduler.schedule(this::startNewGame, 5, TimeUnit.SECONDS);
        }
    }

    private Game createNewGame() {
        Game game = new Game();
        game.setStatus(GameStatus.PLANNED);
        generateProvablyFairResult(game);
        return game;
    }

    private void generateProvablyFairResult(Game game) {
        try {
            SecureRandom random = new SecureRandom();

            byte[] keyBytes = new byte[32];
            random.nextBytes(keyBytes);
            String key = Base64.getEncoder().encodeToString(keyBytes);

            int winningNumber = random.nextInt(37);
            RouletteColor winningColor = determineRouletteColor(winningNumber);

            String result = winningNumber + ":" + winningColor + ":" + key;

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(result.getBytes(StandardCharsets.UTF_8));
            String hash = Base64.getEncoder().encodeToString(hashBytes);

            game.setWinningNumber(winningNumber);
            game.setWinningColor(winningColor);
            game.setResultKey(key);
            game.setResultHash(hash);

        } catch (Exception e) {
            log.error("Error generating provably fair result", e);
            throw new RuntimeException("Failed to generate game result", e);
        }
    }

    private RouletteColor determineRouletteColor(int number) {
        if (number == 0) {
            return RouletteColor.GREEN;
        }
        for (int red : RED_NUMBERS) {
            if (number == red) {
                return RouletteColor.RED;
            }
        }
        return RouletteColor.BLACK;
    }

    @Transactional
    public void transitionTo(GameStatus status, int duration) {
        currentGame.setStatus(status);
        currentGame = gameRepository.save(currentGame);
        remainingSeconds.set(duration);

        log.info("Game {} transitioned to {} ({} seconds)", currentGame.getId(), status, duration);

        broadcastState();
        startCountdown(() -> onPhaseComplete(status));
    }

    private void onPhaseComplete(GameStatus completedPhase) {
        try {
            switch (completedPhase) {
                case BETTING_OPEN -> transitionTo(GameStatus.BETTING_CLOSED, gameConfig.getPhase().getClosed());
                case BETTING_CLOSED -> transitionTo(GameStatus.SPINNING, gameConfig.getPhase().getSpinning());
                case SPINNING -> {
                    transitionTo(GameStatus.FINISHED, gameConfig.getPhase().getResult());
                }
                case FINISHED -> {
                    settleCurrentGame();
                    startNewGame();
                }
                default -> log.warn("Unexpected phase completion: {}", completedPhase);
            }
        } catch (Exception e) {
            log.error("Error in phase transition from {}", completedPhase, e);
            scheduler.schedule(this::startNewGame, 5, TimeUnit.SECONDS);
        }
    }

    private void startCountdown(Runnable onComplete) {
        if (countdownTask != null) {
            countdownTask.cancel(false);
        }

        countdownTask = scheduler.scheduleAtFixedRate(() -> {
            try {
                int remaining = remainingSeconds.decrementAndGet();

                if (remaining > 0) {
                    broadcastState();
                } else if (remaining == 0) {
                    broadcastState();
                    countdownTask.cancel(false);
                    scheduler.execute(onComplete);
                }
            } catch (Exception e) {
                log.error("Error in countdown", e);
            }
        }, 1, 1, TimeUnit.SECONDS);
    }

    private void broadcastState() {
        if (currentGame == null) return;

        GameStateMessage.GameStateMessageBuilder builder = GameStateMessage.builder()
                .gameId(currentGame.getId())
                .status(currentGame.getStatus())
                .remainingSeconds(remainingSeconds.get())
                .resultHash(currentGame.getResultHash());

        if (currentGame.getStatus() == GameStatus.FINISHED ||
            currentGame.getStatus() == GameStatus.SETTLED) {
            builder.winningNumber(currentGame.getWinningNumber())
                   .winningColor(currentGame.getWinningColor().toString())
                   .resultKey(currentGame.getResultKey());
        }

        wsController.broadcastGameState(builder.build());
    }

    @Transactional
    public void settleCurrentGame() {
        if (currentGame != null && currentGame.getStatus() == GameStatus.FINISHED) {
            betService.settleBets(currentGame);
            currentGame.setStatus(GameStatus.SETTLED);
            currentGame = gameRepository.save(currentGame);
            log.info("Game {} settled - Winning: {} {}",
                    currentGame.getId(), currentGame.getWinningNumber(), currentGame.getWinningColor());
        }
    }

    public Game getCurrentGame() {
        return currentGame;
    }

    public int getRemainingSeconds() {
        return remainingSeconds.get();
    }

    public GameStateMessage getCurrentGameState() {
        if (currentGame == null) {
            return null;
        }

        GameStateMessage.GameStateMessageBuilder builder = GameStateMessage.builder()
                .gameId(currentGame.getId())
                .status(currentGame.getStatus())
                .remainingSeconds(remainingSeconds.get())
                .resultHash(currentGame.getResultHash());

        if (currentGame.getStatus() == GameStatus.FINISHED ||
            currentGame.getStatus() == GameStatus.SETTLED) {
            builder.winningNumber(currentGame.getWinningNumber())
                   .winningColor(currentGame.getWinningColor().toString())
                   .resultKey(currentGame.getResultKey());
        }

        return builder.build();
    }
}