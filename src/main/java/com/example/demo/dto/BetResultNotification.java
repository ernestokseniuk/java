package com.example.demo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BetResultNotification {

    private Long gameId;
    private Integer winningNumber;
    private String winningColor;
    private List<BetResult> bets;
    private BigDecimal totalWon;
    private BigDecimal newBalance;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BetResult {
        private Long betId;
        private String betType;
        private String betValue;
        private BigDecimal amount;
        private boolean won;
        private BigDecimal winAmount;
    }
}