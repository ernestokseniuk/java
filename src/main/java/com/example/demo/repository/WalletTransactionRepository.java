package com.example.demo.repository;

import com.example.demo.models.User;
import com.example.demo.models.WalletTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {

    List<WalletTransaction> findByUserOrderByCreatedAtDesc(User user);

    Page<WalletTransaction> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);
}