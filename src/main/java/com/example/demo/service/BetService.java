package com.example.demo.service;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.config.GameConfig;
import com.example.demo.dto.BetResultNotification;
import com.example.demo.dto.BetStatsResponse;
import com.example.demo.dto.PlaceBetRequest;
import com.example.demo.models.Bet;
import com.example.demo.models.Game;
import com.example.demo.models.User;
import com.example.demo.repository.BetRepository;
import com.example.demo.utils.BetType;
import com.example.demo.utils.GameStatus;
import com.example.demo.utils.RouletteColor;
import com.example.demo.utils.TransactionType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class BetService {

    private final BetRepository betRepository;
    private final WalletService walletService;
    private final GameConfig gameConfig;
    private final SimpMessagingTemplate messagingTemplate;

    private static final int[] RED_NUMBERS = {1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36};
    private static final Set<Integer> RED_SET = Set.of(Arrays.stream(RED_NUMBERS).boxed().toArray(Integer[]::new));

    @Transactional
    public Bet placeBet(User user, Game game, PlaceBetRequest request) {
        if (game.getStatus() != GameStatus.BETTING_OPEN) {
            throw new IllegalStateException("Betting is not open for this game");
        }

        BigDecimal amount = request.getAmount();
        if (amount.compareTo(gameConfig.getBet().getMin()) < 0) {
            throw new IllegalArgumentException("Bet amount is below minimum: " + gameConfig.getBet().getMin());
        }
        if (amount.compareTo(gameConfig.getBet().getMax()) > 0) {
            throw new IllegalArgumentException("Bet amount exceeds maximum: " + gameConfig.getBet().getMax());
        }

        BigDecimal currentTotalBets = betRepository.getTotalBetAmountByUserAndGame(user, game);
        if (currentTotalBets.add(amount).compareTo(gameConfig.getBet().getMaxPerGame()) > 0) {
            throw new IllegalArgumentException("Total bets for this game would exceed limit: " + gameConfig.getBet().getMaxPerGame());
        }

        int multiplier = getMultiplier(request.getBetType());
        validateBetValue(request.getBetType(), request.getBetValue());

        walletService.deductBalance(user, amount, TransactionType.BET_PLACED, "game:" + game.getId());

        Bet bet = new Bet();
        bet.setUser(user);
        bet.setGame(game);
        bet.setAmount(amount);
        bet.setBetType(request.getBetType());
        bet.setBetValue(request.getBetValue());
        bet.setMultiplier(multiplier);
        bet.setPotentialPayout(amount.multiply(BigDecimal.valueOf(multiplier)));
        bet.setSettled(false);

        bet = betRepository.save(bet);
        log.info("User {} placed bet: {} on {} {} for game {} - potential payout: {}",
                user.getUsername(), amount, request.getBetType(), request.getBetValue(),
                game.getId(), bet.getPotentialPayout());

        return bet;
    }

    @Transactional
    public Bet cancelBet(User user, Long betId, Game currentGame) {
        Bet bet = betRepository.findById(betId)
                .orElseThrow(() -> new IllegalArgumentException("Bet not found"));

        if (!bet.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Bet does not belong to user");
        }

        if (currentGame == null || !bet.getGame().getId().equals(currentGame.getId())) {
            throw new IllegalStateException("Can only cancel bets for the current game");
        }

        if (currentGame.getStatus() != GameStatus.BETTING_OPEN) {
            throw new IllegalStateException("Betting phase is closed - cannot cancel bet");
        }

        if (bet.isSettled()) {
            throw new IllegalStateException("Bet is already settled - cannot cancel");
        }

        walletService.addBalance(user, bet.getAmount(), TransactionType.REFUND, "bet:" + bet.getId());

        betRepository.delete(bet);

        log.info("User {} cancelled bet {} for game {} - refunded {}",
                user.getUsername(), betId, currentGame.getId(), bet.getAmount());

        return bet;
    }

    @Transactional
    public void settleBets(Game game) {
        List<Bet> unsettledBets = betRepository.findByGameAndSettledFalse(game);

        int winningNumber = game.getWinningNumber();
        RouletteColor winningColor = game.getWinningColor();

        Map<User, List<Bet>> betsByUser = unsettledBets.stream()
                .collect(Collectors.groupingBy(Bet::getUser));

        for (Bet bet : unsettledBets) {
            boolean won = checkWin(bet.getBetType(), bet.getBetValue(), winningNumber, winningColor);

            if (won) {
                BigDecimal winAmount = bet.getPotentialPayout();
                bet.setWinAmount(winAmount);
                walletService.addBalance(bet.getUser(), winAmount, TransactionType.BET_WIN, "bet:" + bet.getId());
                log.info("User {} won {} on bet {} (game {})",
                        bet.getUser().getUsername(), winAmount, bet.getId(), game.getId());
            } else {
                bet.setWinAmount(BigDecimal.ZERO);
            }

            bet.setSettled(true);
            betRepository.save(bet);
        }

        for (Map.Entry<User, List<Bet>> entry : betsByUser.entrySet()) {
            sendBetResultNotification(entry.getKey(), game, entry.getValue());
        }

        log.info("Settled {} bets for game {}", unsettledBets.size(), game.getId());
    }

    private void sendBetResultNotification(User user, Game game, List<Bet> userBets) {
        List<BetResultNotification.BetResult> betResults = userBets.stream()
                .map(bet -> BetResultNotification.BetResult.builder()
                        .betId(bet.getId())
                        .betType(bet.getBetType().toString())
                        .betValue(bet.getBetValue())
                        .amount(bet.getAmount())
                        .won(bet.getWinAmount() != null && bet.getWinAmount().compareTo(BigDecimal.ZERO) > 0)
                        .winAmount(bet.getWinAmount())
                        .build())
                .collect(Collectors.toList());

        BigDecimal totalWon = userBets.stream()
                .map(Bet::getWinAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BetResultNotification notification = BetResultNotification.builder()
                .gameId(game.getId())
                .winningNumber(game.getWinningNumber())
                .winningColor(game.getWinningColor().toString())
                .bets(betResults)
                .totalWon(totalWon)
                .newBalance(user.getBalance())
                .build();

        messagingTemplate.convertAndSendToUser(
                user.getUsername(),
                "/queue/bet-results",
                notification
        );

        log.debug("Sent bet result notification to user {}: totalWon={}", user.getUsername(), totalWon);
    }

    public int getMultiplier(BetType betType) {
        return switch (betType) {
            case STRAIGHT -> 36;
            case SPLIT -> 18;
            case STREET -> 12;
            case CORNER -> 9;
            case LINE -> 6;
            case COLUMN -> 3;
            case DOZEN -> 3;
            case COLOR -> 2;
            case PARITY -> 2;
            case HALF -> 2;
        };
    }

    private void validateBetValue(BetType betType, String betValue) {
        switch (betType) {
            case STRAIGHT -> {
                int num = Integer.parseInt(betValue);
                if (num < 0 || num > 36) {
                    throw new IllegalArgumentException("Invalid number: must be 0-36");
                }
            }
            case SPLIT -> {
                String[] parts = betValue.split(",");
                if (parts.length != 2) {
                    throw new IllegalArgumentException("Split bet requires 2 numbers separated by comma");
                }
                for (String p : parts) {
                    int num = Integer.parseInt(p.trim());
                    if (num < 0 || num > 36) {
                        throw new IllegalArgumentException("Invalid number in split: " + num);
                    }
                }
            }
            case STREET -> {
                String[] parts = betValue.split(",");
                if (parts.length != 3) {
                    throw new IllegalArgumentException("Street bet requires 3 numbers");
                }
            }
            case CORNER -> {
                String[] parts = betValue.split(",");
                if (parts.length != 4) {
                    throw new IllegalArgumentException("Corner bet requires 4 numbers");
                }
            }
            case LINE -> {
                String[] parts = betValue.split(",");
                if (parts.length != 6) {
                    throw new IllegalArgumentException("Line bet requires 6 numbers");
                }
            }
            case COLUMN -> {
                int col = Integer.parseInt(betValue);
                if (col < 1 || col > 3) {
                    throw new IllegalArgumentException("Column must be 1, 2, or 3");
                }
            }
            case DOZEN -> {
                int dozen = Integer.parseInt(betValue);
                if (dozen < 1 || dozen > 3) {
                    throw new IllegalArgumentException("Dozen must be 1, 2, or 3");
                }
            }
            case COLOR -> {
                if (!betValue.equalsIgnoreCase("RED") && !betValue.equalsIgnoreCase("BLACK")) {
                    throw new IllegalArgumentException("Color must be RED or BLACK");
                }
            }
            case PARITY -> {
                if (!betValue.equalsIgnoreCase("EVEN") && !betValue.equalsIgnoreCase("ODD")) {
                    throw new IllegalArgumentException("Parity must be EVEN or ODD");
                }
            }
            case HALF -> {
                if (!betValue.equalsIgnoreCase("LOW") && !betValue.equalsIgnoreCase("HIGH")) {
                    throw new IllegalArgumentException("Half must be LOW or HIGH");
                }
            }
        }
    }

    private boolean checkWin(BetType betType, String betValue, int winningNumber, RouletteColor winningColor) {
        return switch (betType) {
            case STRAIGHT -> Integer.parseInt(betValue) == winningNumber;
            case SPLIT, STREET, CORNER, LINE -> {
                String[] parts = betValue.split(",");
                for (String p : parts) {
                    if (Integer.parseInt(p.trim()) == winningNumber) {
                        yield true;
                    }
                }
                yield false;
            }
            case COLUMN -> {
                if (winningNumber == 0) yield false;
                int col = Integer.parseInt(betValue);
                yield (winningNumber % 3) == (col % 3);
            }
            case DOZEN -> {
                if (winningNumber == 0) yield false;
                int dozen = Integer.parseInt(betValue);
                int winDozen = ((winningNumber - 1) / 12) + 1;
                yield dozen == winDozen;
            }
            case COLOR -> {
                if (winningNumber == 0) yield false;
                boolean isRed = RED_SET.contains(winningNumber);
                yield (betValue.equalsIgnoreCase("RED") && isRed) ||
                      (betValue.equalsIgnoreCase("BLACK") && !isRed);
            }
            case PARITY -> {
                if (winningNumber == 0) yield false;
                boolean isEven = winningNumber % 2 == 0;
                yield (betValue.equalsIgnoreCase("EVEN") && isEven) ||
                      (betValue.equalsIgnoreCase("ODD") && !isEven);
            }
            case HALF -> {
                if (winningNumber == 0) yield false;
                boolean isLow = winningNumber >= 1 && winningNumber <= 18;
                yield (betValue.equalsIgnoreCase("LOW") && isLow) ||
                      (betValue.equalsIgnoreCase("HIGH") && !isLow);
            }
        };
    }

    public List<Bet> getBetsByGame(Game game) {
        return betRepository.findByGame(game);
    }

    public List<Bet> getUserBetsForGame(User user, Game game) {
        return betRepository.findByUserAndGame(user, game);
    }

    public Page<Bet> getUserBetHistory(User user, Pageable pageable) {
        return betRepository.findByUserOrderByCreatedAtDesc(user, pageable);
    }

    public BetStatsResponse getUserStats(User user) {
        long totalBets = betRepository.countByUser(user);
        BigDecimal totalWagered = betRepository.getTotalWageredByUser(user);
        BigDecimal totalWon = betRepository.getTotalWonByUser(user);
        BigDecimal netProfit = totalWon.subtract(totalWagered);

        long wins = betRepository.countWinsByUser(user);
        double winRate = totalBets > 0 ? (double) wins / totalBets : 0.0;
        winRate = Math.round(winRate * 100.0) / 100.0;

        return new BetStatsResponse(totalBets, totalWagered, totalWon, netProfit, winRate);
    }
}