package com.example.demo.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

@Data
@Configuration
@ConfigurationProperties(prefix = "game")
public class GameConfig {

    private Phase phase = new Phase();
    private Bet bet = new Bet();

    @Data
    public static class Phase {
        private int betting = 20;
        private int closed = 5;
        private int spinning = 10;
        private int result = 5;
    }

    @Data
    public static class Bet {
        private BigDecimal min = BigDecimal.ONE;
        private BigDecimal max = new BigDecimal("1000");
        private BigDecimal maxPerGame = new BigDecimal("5000");
    }
}