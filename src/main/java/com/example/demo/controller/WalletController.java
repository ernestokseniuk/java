package com.example.demo.controller;

import com.example.demo.dto.BalanceResponse;
import com.example.demo.dto.DepositRequest;
import com.example.demo.dto.TransactionResponse;
import com.example.demo.models.User;
import com.example.demo.models.WalletTransaction;
import com.example.demo.service.UserService;
import com.example.demo.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;
    private final UserService userService;

    @PostMapping("/deposit")
    public ResponseEntity<BalanceResponse> deposit(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody DepositRequest request) {

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        BigDecimal newBalance = walletService.deposit(user, request.getAmount());
        return ResponseEntity.ok(new BalanceResponse(newBalance));
    }

    @GetMapping("/balance")
    public ResponseEntity<BalanceResponse> getBalance(
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        return ResponseEntity.ok(new BalanceResponse(user.getBalance()));
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionResponse>> getTransactions(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Pageable pageable = PageRequest.of(page, size);
        Page<WalletTransaction> transactions = walletService.getTransactionHistory(user, pageable);

        List<TransactionResponse> response = transactions.getContent().stream()
                .map(TransactionResponse::fromTransaction)
                .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }
}