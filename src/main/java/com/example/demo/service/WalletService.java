package com.example.demo.service;

import com.example.demo.models.User;
import com.example.demo.models.WalletTransaction;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.WalletTransactionRepository;
import com.example.demo.utils.TransactionType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class WalletService {

    private final UserRepository userRepository;
    private final WalletTransactionRepository transactionRepository;

    @Transactional
    public BigDecimal deposit(User user, BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deposit amount must be positive");
        }

        BigDecimal newBalance = user.getBalance().add(amount);
        user.setBalance(newBalance);
        userRepository.save(user);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setUser(user);
        transaction.setAmount(amount);
        transaction.setBalanceAfter(newBalance);
        transaction.setType(TransactionType.DEPOSIT);
        transactionRepository.save(transaction);

        log.info("User {} deposited {} - new balance: {}", user.getUsername(), amount, newBalance);
        return newBalance;
    }

    @Transactional
    public BigDecimal deductBalance(User user, BigDecimal amount, TransactionType type, String referenceId) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }

        if (user.getBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient balance");
        }

        BigDecimal newBalance = user.getBalance().subtract(amount);
        user.setBalance(newBalance);
        userRepository.save(user);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setUser(user);
        transaction.setAmount(amount.negate());
        transaction.setBalanceAfter(newBalance);
        transaction.setType(type);
        transaction.setReferenceId(referenceId);
        transactionRepository.save(transaction);

        log.info("User {} - {} {} - new balance: {}", user.getUsername(), type, amount, newBalance);
        return newBalance;
    }

    @Transactional
    public BigDecimal addBalance(User user, BigDecimal amount, TransactionType type, String referenceId) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }

        BigDecimal newBalance = user.getBalance().add(amount);
        user.setBalance(newBalance);
        userRepository.save(user);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setUser(user);
        transaction.setAmount(amount);
        transaction.setBalanceAfter(newBalance);
        transaction.setType(type);
        transaction.setReferenceId(referenceId);
        transactionRepository.save(transaction);

        log.info("User {} - {} {} - new balance: {}", user.getUsername(), type, amount, newBalance);
        return newBalance;
    }

    public BigDecimal getBalance(User user) {
        return user.getBalance();
    }

    public Page<WalletTransaction> getTransactionHistory(User user, Pageable pageable) {
        return transactionRepository.findByUserOrderByCreatedAtDesc(user, pageable);
    }
}