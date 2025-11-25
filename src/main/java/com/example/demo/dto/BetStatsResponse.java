package com.example.demo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class BetStatsResponse {
    private long totalBets;
    private BigDecimal totalWagered;
    private BigDecimal totalWon;
    private BigDecimal netProfit;
    private double winRate;
}