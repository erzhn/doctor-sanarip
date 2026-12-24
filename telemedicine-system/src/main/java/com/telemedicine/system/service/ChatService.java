package com.telemedicine.system.service;

import com.telemedicine.system.model.ChatMessage;
import com.telemedicine.system.repository.ChatMessageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ChatService {

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    public ChatMessage sendMessage(ChatMessage message) {
        return chatMessageRepository.save(message);
    }

    public List<ChatMessage> getMessages(Long appointmentId) {
        return chatMessageRepository.findByAppointmentIdOrderByCreatedAtAsc(appointmentId);
    }

    public Long getUnreadCount(Long appointmentId, Long userId) {
        return chatMessageRepository.countByAppointmentIdAndIsReadFalseAndSenderIdNot(appointmentId, userId);
    }

    public void markAsRead(Long messageId) {
        ChatMessage message = chatMessageRepository.findById(messageId).orElse(null);
        if (message != null) {
            message.setIsRead(true);
            chatMessageRepository.save(message);
        }
    }
}