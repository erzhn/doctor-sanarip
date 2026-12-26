package com.telemedicine.system.service;

import com.telemedicine.system.dto.DoctorProfileForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.Specialty;
import com.telemedicine.system.repository.DoctorRepository;
import com.telemedicine.system.repository.SpecialtyRepository;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;
    private final NotificationService notificationService;

    /** Врачи, доступные пациентам. sort: rating, price или по ФИО. */
    @Transactional(readOnly = true)
    public List<Doctor> search(String text, Long specialtyId, BigDecimal minRating, String sort) {
        Sort order = switch (sort == null ? "" : sort) {
            case "rating" -> Sort.by(Sort.Direction.DESC, "rating").and(Sort.by("user.fullName"));
            case "price" -> Sort.by("consultationPrice", "user.fullName");
            default -> Sort.by("user.fullName");
        };
        List<Doctor> doctors = doctorRepository.search(
                text == null ? "" : text.trim().toLowerCase(Locale.ROOT),
                specialtyId == null ? 0 : specialtyId,
                minRating == null ? BigDecimal.ZERO : minRating,
                order);
        if (!"price".equals(sort)) {
            return doctors;
        }
        // Врачи без цены не самые дешёвые, им место в конце. Остальной порядок сохраняется
        return doctors.stream().sorted(Comparator.comparing(doctor -> !doctor.isPriceSpecified())).toList();
    }

    @Transactional(readOnly = true)
    public Doctor getAvailable(Long id) {
        return doctorRepository.findByIdAndApprovedTrueAndUserEnabledTrue(id)
                .orElseThrow(() -> new NotFoundException("Врач не найден"));
    }

    /** То же для записи на приём: до её сохранения врача нельзя ни заблокировать, ни снять с проверки. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Doctor getAvailableForBooking(Long id) {
        doctorRepository.findByIdForShare(id);
        return getAvailable(id);
    }

    /** Врач вместе с блокировкой до конца транзакции: изменения его расписания идут по очереди. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Doctor getForUpdate(Long userId) {
        return doctorRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("Профиль врача не найден"));
    }

    @Transactional(readOnly = true)
    public Doctor getByUserId(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Профиль врача не найден"));
    }

    /** Профили врачей по номерам пользователей. Для пациентов и администраторов профиля нет. */
    @Transactional(readOnly = true)
    public Map<Long, Doctor> findByUserIds(Collection<Long> userIds) {
        return doctorRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(d -> d.getUser().getId(), d -> d));
    }

    /**
     * Администратор подтверждал врача с прежней специальностью, поэтому новую нужно проверить заново.
     *
     * @return true, если профиль отправлен на повторную проверку
     */
    @Transactional
    public boolean updateProfile(Long userId, DoctorProfileForm form) {
        Doctor doctor = getForUpdate(userId);
        Specialty before = doctor.getSpecialty();
        Specialty after = specialtyRepository.findById(form.getSpecialtyId())
                .orElseThrow(() -> new BusinessException("Выберите специальность из списка"));
        boolean needsReview = doctor.isApproved() && !before.getId().equals(after.getId());
        if (needsReview) {
            doctor.setApproved(false);
            notificationService.sendToAdmins("Врач сменил специальность",
                    "%s: %s → %s".formatted(doctor.getUser().getFullName(), before.getName(), after.getName()), "/admin/users");
        }
        doctor.setSpecialty(after);
        doctor.setBio(form.getBio());
        doctor.setYearsExperience(form.getYearsExperience());
        doctor.setConsultationPrice(form.getConsultationPrice());
        doctor.setLanguages(form.getLanguages().trim());
        return needsReview;
    }

    /** @param specialtyId специальность, которую видел администратор: врач мог успеть её сменить */
    @Transactional
    public void approve(Long userId, Long specialtyId) {
        Doctor doctor = getForUpdate(userId);
        if (!doctor.getSpecialty().getId().equals(specialtyId)) {
            throw new BusinessException("Врач только что сменил специальность, проверьте его ещё раз");
        }
        if (!doctor.isApproved()) {
            doctor.setApproved(true);
            notificationService.send(doctor.getUser(), "Профиль подтверждён",
                    "Теперь пациенты видят вас в списке врачей.", "/doctor/slots");
        }
    }
}
