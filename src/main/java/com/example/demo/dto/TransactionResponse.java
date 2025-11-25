package com.example.demo.dto;

import com.example.demo.models.WalletTransaction;
import com.example.demo.utils.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class TransactionResponse {
    private Long id;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private TransactionType type;
    private String referenceId;
    private LocalDateTime createdAt;

    public static TransactionResponse fromTransaction(WalletTransaction transaction) {
        return new TransactionResponse(
            transaction.getId(),
            transaction.getAmount(),
            transaction.getBalanceAfter(),
            transaction.getType(),
            transaction.getReferenceId(),
            transaction.getCreatedAt()
        );
    }
}