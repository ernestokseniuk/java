package com.example.demo.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.dto.ChatMessageResponse;
import com.example.demo.models.ChatMessage;
import com.example.demo.models.User;
import com.example.demo.repository.ChatMessageRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @Transactional
    public ChatMessageResponse sendMessage(User user, String message) {
        String sanitizedMessage = sanitizeMessage(message);

        ChatMessage chatMessage = new ChatMessage();
        chatMessage.setUser(user);
        chatMessage.setMessage(sanitizedMessage);

        chatMessage = chatMessageRepository.save(chatMessage);

        ChatMessageResponse response = ChatMessageResponse.fromEntity(chatMessage);

        messagingTemplate.convertAndSend("/topic/chat", response);

        log.info("User {} sent chat message: {}", user.getUsername(), sanitizedMessage);

        return response;
    }

    public List<ChatMessageResponse> getRecentMessages(int limit) {
        List<ChatMessage> messages = chatMessageRepository
                .findAllByOrderByCreatedAtDesc(PageRequest.of(0, limit));

        return messages.stream()
                .sorted((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()))
                .map(ChatMessageResponse::fromEntity)
                .collect(Collectors.toList());
    }

    private String sanitizeMessage(String message) {
        if (message == null) {
            return "";
        }
        String sanitized = message.trim();
        if (sanitized.length() > 500) {
            sanitized = sanitized.substring(0, 500);
        }
        sanitized = sanitized
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
        return sanitized;
    }
}