package com.example.demo.dto;

import com.example.demo.models.ChatMessage;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageResponse {

    private Long id;
    private String username;
    private String message;
    private LocalDateTime createdAt;

    public static ChatMessageResponse fromEntity(ChatMessage entity) {
        return ChatMessageResponse.builder()
                .id(entity.getId())
                .username(entity.getUser().getUsername())
                .message(entity.getMessage())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}