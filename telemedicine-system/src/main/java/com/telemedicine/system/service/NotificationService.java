package com.telemedicine.system.service;

import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Notification;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.model.User;
import com.telemedicine.system.repository.NotificationRepository;
import com.telemedicine.system.repository.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Transactional
    public void send(User user, String title, String message, String link) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setLink(link);
        notificationRepository.save(notification);
    }

    @Transactional
    public void sendToAdmins(String title, String message, String link) {
        for (User admin : userRepository.findByRoleAndEnabledTrue(Role.ADMIN)) {
            send(admin, title, message, link);
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> findLatest(Long userId) {
        return notificationRepository.findTop100ByUserIdOrderByCreatedAtDescIdDesc(userId);
    }

    @Transactional(readOnly = true)
    public long countUnread(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    /** Отмечает своё уведомление прочитанным и возвращает путь, куда оно ведёт. */
    @Transactional
    public String open(Long userId, Long notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NotFoundException("Уведомление не найдено"));
        notification.setRead(true);
        return notification.getLink() == null ? "/notifications" : notification.getLink();
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllRead(userId);
    }
}
