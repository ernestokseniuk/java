package com.example.demo.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import com.example.demo.models.Game;
import com.example.demo.repository.GameRepository;
import com.example.demo.utils.GameStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
@Service
@RequiredArgsConstructor
@Slf4j
public class GameService {

    private final GameRepository gameRepository;

    public Optional<Game> findById(Long id) {
        return gameRepository.findById(id);
    }

    public List<Game> getFinishedGames(int limit) {
        return gameRepository.findByStatusInOrderByCreatedAtDesc(
            List.of(GameStatus.FINISHED, GameStatus.SETTLED),
            PageRequest.of(0, limit)
        );
    }

    public List<Game> getGamesByStatus(GameStatus status) {
        return gameRepository.findByStatus(status);
    }
}