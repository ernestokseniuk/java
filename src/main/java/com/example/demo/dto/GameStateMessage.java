package com.example.demo.dto;

import com.example.demo.utils.GameStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GameStateMessage {
    private Long gameId;
    private GameStatus status;
    private int remainingSeconds;
    private Integer winningNumber;
    private String winningColor;
    private String resultHash;
    private String resultKey;
}