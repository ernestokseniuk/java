package com.example.demo.dto;

import com.example.demo.utils.BetType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PlaceBetRequest {

    @NotNull(message = "Bet type is required")
    private BetType betType;

    @NotBlank(message = "Bet value is required")
    private String betValue;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    private BigDecimal amount;
}