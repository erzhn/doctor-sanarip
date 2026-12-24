package com.telemedicine.system.service;

import com.telemedicine.system.dto.ReviewForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.Review;
import com.telemedicine.system.repository.ReviewRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final AppointmentService appointmentService;

    /** Отзыв оставляет только пациент после завершённого приёма и только один раз. */
    @Transactional
    public void add(Long patientId, Long appointmentId, ReviewForm form) {
        Appointment appointment = appointmentService.getForPatient(appointmentId, patientId);
        if (!appointment.isCompleted()) {
            throw new BusinessException("Отзыв можно оставить после завершённой консультации");
        }
        if (reviewRepository.existsByAppointmentId(appointmentId)) {
            throw new BusinessException("Вы уже оценили эту консультацию");
        }
        Doctor doctor = appointment.getDoctor();
        Review review = new Review();
        review.setAppointment(appointment);
        review.setDoctor(doctor);
        review.setPatient(appointment.getPatient());
        review.setRating(form.getRating());
        review.setComment(form.getComment() == null || form.getComment().isBlank() ? null : form.getComment().trim());
        reviewRepository.saveAndFlush(review);

        doctor.setRating(BigDecimal.valueOf(reviewRepository.averageRating(doctor.getId())).setScale(1, RoundingMode.HALF_UP));
        doctor.setTotalReviews((int) reviewRepository.countByDoctorId(doctor.getId()));
    }

    @Transactional(readOnly = true)
    public List<Review> findByDoctor(Long doctorId) {
        return reviewRepository.findByDoctorIdOrderByCreatedAtDesc(doctorId);
    }

    @Transactional(readOnly = true)
    public Optional<Review> findByAppointment(Long appointmentId) {
        return reviewRepository.findByAppointmentId(appointmentId);
    }
}
