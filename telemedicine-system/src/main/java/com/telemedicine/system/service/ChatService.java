package com.telemedicine.system.service;

import com.telemedicine.system.dto.ChatMessageDto;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.ChatMessage;
import com.telemedicine.system.model.User;
import com.telemedicine.system.repository.ChatMessageRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChatService {

    private static final int MAX_LENGTH = 2000;

    private final ChatMessageRepository messageRepository;
    private final AppointmentService appointmentService;
    private final NotificationService notificationService;

    /** Запись, чат которой открыт этому пользователю. */
    @Transactional(readOnly = true)
    public Appointment getChat(Long appointmentId, Long userId) {
        Appointment appointment = appointmentService.getForParticipant(appointmentId, userId);
        if (!appointment.isChatAvailable()) {
            throw new BusinessException("Чат откроется, когда врач подтвердит запись");
        }
        return appointment;
    }

    /** Сообщения новее afterId. Входящие при этом отмечаются прочитанными. */
    @Transactional
    public List<ChatMessageDto> read(Long appointmentId, Long userId, Long afterId) {
        getChat(appointmentId, userId);
        List<ChatMessageDto> messages = messageRepository
                .findByAppointmentIdAndIdGreaterThanOrderById(appointmentId, afterId).stream()
                .map(message -> ChatMessageDto.of(message, userId))
                .toList();
        if (messages.stream().anyMatch(message -> !message.mine())) {
            messageRepository.markReadBy(appointmentId, userId);
        }
        return messages;
    }

    @Transactional
    public ChatMessageDto send(Long appointmentId, Long senderId, String text) {
        Appointment appointment = getChat(appointmentId, senderId);
        if (text == null || text.isBlank()) {
            throw new BusinessException("Введите сообщение");
        }
        if (text.length() > MAX_LENGTH) {
            throw new BusinessException("Сообщение длиннее %d символов".formatted(MAX_LENGTH));
        }
        User doctor = appointment.getDoctor().getUser();
        boolean fromPatient = appointment.getPatient().getId().equals(senderId);
        User sender = fromPatient ? appointment.getPatient() : doctor;
        User recipient = fromPatient ? doctor : appointment.getPatient();

        // Одно уведомление на серию непрочитанных сообщений, а не на каждое
        if (!messageRepository.existsByAppointmentIdAndSenderIdAndReadFalse(appointmentId, senderId)) {
            notificationService.send(recipient, "Новое сообщение", sender.getFullName(), "/chat/" + appointmentId);
        }
        ChatMessage message = new ChatMessage();
        message.setAppointment(appointment);
        message.setSender(sender);
        message.setMessage(text.trim());
        return ChatMessageDto.of(messageRepository.save(message), senderId);
    }
}
