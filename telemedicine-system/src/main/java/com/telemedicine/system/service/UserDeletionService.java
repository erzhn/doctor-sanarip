package com.telemedicine.system.service;

import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.model.User;
import com.telemedicine.system.repository.AppointmentRepository;
import com.telemedicine.system.repository.DoctorRepository;
import com.telemedicine.system.repository.DoctorSlotRepository;
import com.telemedicine.system.repository.NotificationRepository;
import com.telemedicine.system.repository.OrderRepository;
import com.telemedicine.system.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Удаляет учётные записи, созданные по ошибке или так и не использованные.
 * Пользователя с приёмами или заказами удалить нельзя: вместе с ним пропала бы чужая медицинская история.
 */
@Service
@RequiredArgsConstructor
public class UserDeletionService {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorSlotRepository slotRepository;
    private final AppointmentRepository appointmentRepository;
    private final OrderRepository orderRepository;
    private final NotificationRepository notificationRepository;
    private final UserService userService;
    private final DoctorService doctorService;

    @Transactional
    public void delete(Long adminId, Long userId) {
        if (adminId.equals(userId)) {
            throw new BusinessException("Нельзя удалить самого себя");
        }
        // Порядок блокировок тот же, что при записи: пользователь, слоты, врач
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден"));
        Doctor doctor = null;
        if (user.getRole() == Role.DOCTOR) {
            slotRepository.lockAllOfDoctor(userId);
            doctor = doctorService.getForUpdate(userId);
        }
        if (appointmentRepository.existsByParticipant(userId) || orderRepository.existsByPatientId(userId)) {
            throw new BusinessException("У пользователя есть записи на приём или заказы, удалить его нельзя. Заблокируйте его");
        }
        userService.signOut(user, null);
        notificationRepository.deleteByUserId(userId);
        if (doctor != null) {
            slotRepository.deleteByDoctorId(doctor.getId());
            doctorRepository.delete(doctor);
        }
        userRepository.delete(user);
    }
}
