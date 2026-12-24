package com.telemedicine.system.service;

import com.telemedicine.system.dto.DoctorProfileForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.repository.DoctorRepository;
import com.telemedicine.system.repository.SpecialtyRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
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
        return doctorRepository.search(
                text == null ? "" : text.trim().toLowerCase(Locale.ROOT),
                specialtyId == null ? 0 : specialtyId,
                minRating == null ? BigDecimal.ZERO : minRating,
                order);
    }

    @Transactional(readOnly = true)
    public Doctor getAvailable(Long id) {
        return doctorRepository.findByIdAndApprovedTrueAndUserEnabledTrue(id)
                .orElseThrow(() -> new NotFoundException("Врач не найден"));
    }

    @Transactional(readOnly = true)
    public Doctor getByUserId(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Профиль врача не найден"));
    }

    @Transactional(readOnly = true)
    public Map<Long, Doctor> findAllByUserId() {
        return doctorRepository.findAllByOrderById().stream()
                .collect(Collectors.toMap(d -> d.getUser().getId(), d -> d));
    }

    @Transactional
    public void updateProfile(Long userId, DoctorProfileForm form) {
        Doctor doctor = getByUserId(userId);
        doctor.setSpecialty(specialtyRepository.findById(form.getSpecialtyId())
                .orElseThrow(() -> new BusinessException("Выберите специальность из списка")));
        doctor.setBio(form.getBio());
        doctor.setYearsExperience(form.getYearsExperience());
        doctor.setConsultationPrice(form.getConsultationPrice());
        doctor.setLanguages(form.getLanguages().trim());
    }

    @Transactional
    public void approve(Long userId) {
        Doctor doctor = getByUserId(userId);
        if (!doctor.isApproved()) {
            doctor.setApproved(true);
            notificationService.send(doctor.getUser(), "Профиль подтверждён",
                    "Теперь пациенты видят вас в списке врачей.", "/doctor/slots");
        }
    }
}
