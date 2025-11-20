package com.example.demo.repository;

import com.example.demo.models.Bet;
import com.example.demo.models.Game;
import com.example.demo.models.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface BetRepository extends JpaRepository<Bet, Long> {

    List<Bet> findByGame(Game game);

    List<Bet> findByGameAndSettledFalse(Game game);

    List<Bet> findByUser(User user);

    Page<Bet> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    List<Bet> findByUserAndGame(User user, Game game);

    @Query("SELECT COALESCE(SUM(b.amount), 0) FROM Bet b WHERE b.user = :user AND b.game = :game")
    BigDecimal getTotalBetAmountByUserAndGame(@Param("user") User user, @Param("game") Game game);

    @Query("SELECT COUNT(b) FROM Bet b WHERE b.user = :user")
    long countByUser(@Param("user") User user);

    @Query("SELECT COALESCE(SUM(b.amount), 0) FROM Bet b WHERE b.user = :user")
    BigDecimal getTotalWageredByUser(@Param("user") User user);

    @Query("SELECT COALESCE(SUM(b.winAmount), 0) FROM Bet b WHERE b.user = :user AND b.winAmount > 0")
    BigDecimal getTotalWonByUser(@Param("user") User user);

    @Query("SELECT COUNT(b) FROM Bet b WHERE b.user = :user AND b.winAmount > 0")
    long countWinsByUser(@Param("user") User user);
}