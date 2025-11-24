package com.example.demo.dto;

import com.example.demo.models.Bet;
import com.example.demo.utils.BetType;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class BetResponse {
    private Long id;
    private Long gameId;
    private BetType betType;
    private String betValue;
    private BigDecimal amount;
    private BigDecimal potentialPayout;
    private int multiplier;
    private boolean settled;
    private BigDecimal winAmount;
    private LocalDateTime createdAt;

    public static BetResponse fromBet(Bet bet) {
        return new BetResponse(
            bet.getId(),
            bet.getGame().getId(),
            bet.getBetType(),
            bet.getBetValue(),
            bet.getAmount(),
            bet.getPotentialPayout(),
            bet.getMultiplier(),
            bet.isSettled(),
            bet.getWinAmount(),
            bet.getCreatedAt()
        );
    }
}