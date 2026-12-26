package com.telemedicine.system.dto;

import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.DoctorSlot;
import com.telemedicine.system.model.MedicalRecord;
import com.telemedicine.system.model.Prescription;
import com.telemedicine.system.model.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Модели REST API. Сущности наружу не отдаются, чтобы не раскрыть лишние поля. */
public final class ApiModels {

    private ApiModels() {
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {
    }

    public record MeResponse(Long id, String username, String fullName, Role role) {
    }

    public record DoctorResponse(Long id, String fullName, String specialty, String bio, int yearsExperience,
                                 BigDecimal consultationPrice, BigDecimal rating, int totalReviews) {

        public static DoctorResponse of(Doctor d) {
            return new DoctorResponse(d.getId(), d.getUser().getFullName(), d.getSpecialty().getName(), d.getBio(),
                    d.getYearsExperience(), d.getConsultationPrice(), d.getRating(), d.getTotalReviews());
        }
    }

    public record SlotResponse(Long id, LocalDateTime start, LocalDateTime end) {

        public static SlotResponse of(DoctorSlot s) {
            return new SlotResponse(s.getId(), s.getStartTime(), s.getEndTime());
        }
    }

    public record BookingRequest(@NotNull Long slotId) {
    }

    public record AppointmentResponse(Long id, LocalDateTime dateTime, AppointmentStatus status,
                                      String patient, String doctor, String specialty) {

        public static AppointmentResponse of(Appointment a) {
            return new AppointmentResponse(a.getId(), a.getDateTime(), a.getStatus(), a.getPatient().getFullName(),
                    a.getDoctor().getUser().getFullName(), a.getDoctor().getSpecialty().getName());
        }
    }

    public record MedicalRecordResponse(String diagnosis, String notes, String recommendations, LocalDateTime updatedAt) {

        public static MedicalRecordResponse of(MedicalRecord r) {
            return new MedicalRecordResponse(r.getDiagnosis(), r.getNotes(), r.getRecommendations(), r.getUpdatedAt());
        }
    }

    /** @param remaining сколько упаковок из quantity ещё можно заказать до validUntil включительно */
    public record PrescriptionResponse(Long id, String medicine, String dosage, String instructions,
                                       int quantity, int remaining, LocalDate validUntil, LocalDateTime createdAt) {

        public static PrescriptionResponse of(Prescription p) {
            return new PrescriptionResponse(p.getId(), p.getMedicine().getName(), p.getDosage(), p.getInstructions(),
                    p.getQuantity(), p.getRemaining(), p.getValidUntil(), p.getCreatedAt());
        }
    }
}
