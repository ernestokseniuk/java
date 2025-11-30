package com.example.demo.controller;

import com.example.demo.dto.GameStateMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
@Slf4j
public class GameWebSocketController {

    private final SimpMessagingTemplate messagingTemplate;

    public void broadcastGameState(GameStateMessage message) {
        messagingTemplate.convertAndSend("/topic/game", message);
        log.debug("Broadcast game state: status={}, remaining={}s",
                 message.getStatus(), message.getRemainingSeconds());
    }

    public void sendToUser(String username, Object message) {
        messagingTemplate.convertAndSendToUser(username, "/queue/bets", message);
    }
}