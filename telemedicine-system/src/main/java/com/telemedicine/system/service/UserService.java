package com.telemedicine.system.service;

import com.telemedicine.system.dto.PasswordForm;
import com.telemedicine.system.dto.ProfileForm;
import com.telemedicine.system.dto.UserForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.model.User;
import com.telemedicine.system.repository.DoctorRepository;
import com.telemedicine.system.repository.SpecialtyRepository;
import com.telemedicine.system.repository.UserRepository;
import com.telemedicine.system.security.UserPrincipal;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;
    private final NotificationService notificationService;
    private final PasswordEncoder passwordEncoder;
    private final SessionRegistry sessionRegistry;

    /** «Ivan» и «ivan» считаются одним логином. */
    public static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Создаёт пользователя, а для врача сразу и профиль: в одной транзакции,
     * чтобы не оставалось врачей без профиля.
     *
     * @param trusted true, если данные ввёл администратор: врача не нужно проверять отдельно
     */
    @Transactional
    public User create(UserForm form, boolean trusted) {
        String username = normalizeUsername(form.getUsername());
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException("Логин уже занят, выберите другой");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(form.getPassword()));
        user.setFullName(form.getFullName().trim());
        user.setPhone(blankToNull(form.getPhone()));
        user.setEmail(blankToNull(form.getEmail()));
        user.setRole(form.getRole());
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException("Логин уже занят, выберите другой");
        }
        if (form.getRole() == Role.DOCTOR) {
            createDoctorProfile(user, form, trusted);
        }
        return user;
    }

    private void createDoctorProfile(User user, UserForm form, boolean approved) {
        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(specialtyRepository.findById(form.getSpecialtyId())
                .orElseThrow(() -> new BusinessException("Выберите специальность из списка")));
        doctor.setBio(blankToNull(form.getBio()));
        doctor.setApproved(approved);
        doctorRepository.save(doctor);
        if (!approved) {
            for (User admin : userRepository.findByRoleAndEnabledTrue(Role.ADMIN)) {
                notificationService.send(admin, "Новый врач ждёт проверки", user.getFullName(), "/admin/users");
            }
        }
    }

    @Transactional(readOnly = true)
    public User getById(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("Пользователь не найден"));
    }

    @Transactional(readOnly = true)
    public List<User> findAll() {
        return userRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public void updateProfile(Long userId, ProfileForm form) {
        User user = getById(userId);
        user.setFullName(form.getFullName().trim());
        user.setPhone(blankToNull(form.getPhone()));
        user.setEmail(blankToNull(form.getEmail()));
    }

    @Transactional
    public void changePassword(Long userId, PasswordForm form) {
        User user = getById(userId);
        if (!passwordEncoder.matches(form.getCurrentPassword(), user.getPassword())) {
            throw new BusinessException("Текущий пароль введён неверно");
        }
        user.setPassword(passwordEncoder.encode(form.getNewPassword()));
    }

    @Transactional
    public void setEnabled(Long adminId, Long userId, boolean enabled) {
        if (adminId.equals(userId)) {
            throw new BusinessException("Нельзя заблокировать самого себя");
        }
        User user = getById(userId);
        user.setEnabled(enabled);
        if (!enabled) {
            endSessions(user.getUsername());
        }
    }

    /** Меняет роль между пациентом и администратором. Врачу нужен профиль, поэтому его создают отдельно. */
    @Transactional
    public void changeRole(Long adminId, Long userId, Role role) {
        if (adminId.equals(userId)) {
            throw new BusinessException("Нельзя изменить собственную роль");
        }
        User user = getById(userId);
        if (user.getRole() == Role.DOCTOR || role == Role.DOCTOR) {
            throw new BusinessException("Роль врача связана с профилем: создайте отдельную учётную запись врача");
        }
        user.setRole(role);
        endSessions(user.getUsername());
    }

    /** Завершает открытые сессии, чтобы блокировка и новая роль подействовали сразу. */
    private void endSessions(String username) {
        for (Object principal : sessionRegistry.getAllPrincipals()) {
            if (principal instanceof UserPrincipal user && user.getUsername().equals(username)) {
                sessionRegistry.getAllSessions(principal, false).forEach(SessionInformation::expireNow);
            }
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
