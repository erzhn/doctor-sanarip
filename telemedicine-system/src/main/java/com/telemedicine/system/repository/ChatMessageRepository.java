package com.telemedicine.system.repository;

import com.telemedicine.system.model.ChatMessage;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = "sender")
    List<ChatMessage> findByAppointmentIdAndIdGreaterThanOrderById(Long appointmentId, Long afterId);

    boolean existsByAppointmentIdAndSenderIdAndReadFalse(Long appointmentId, Long senderId);

    @Modifying
    @Query("update ChatMessage m set m.read = true where m.appointment.id = :appointmentId and m.sender.id <> :readerId and m.read = false")
    void markReadBy(Long appointmentId, Long readerId);
}
