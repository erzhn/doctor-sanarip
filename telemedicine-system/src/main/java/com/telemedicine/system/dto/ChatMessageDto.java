package com.telemedicine.system.dto;

import com.telemedicine.system.model.ChatMessage;
import java.time.LocalDateTime;

public record ChatMessageDto(Long id, String text, String sender, boolean mine, LocalDateTime sentAt) {

    public static ChatMessageDto of(ChatMessage message, Long viewerId) {
        return new ChatMessageDto(message.getId(), message.getMessage(), message.getSender().getFullName(),
                message.getSender().getId().equals(viewerId), message.getCreatedAt());
    }
}
