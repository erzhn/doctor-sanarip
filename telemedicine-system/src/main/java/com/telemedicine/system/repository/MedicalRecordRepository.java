package com.telemedicine.system.repository;

import com.telemedicine.system.model.MedicalRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {
    Optional<MedicalRecord> findByAppointmentId(Long appointmentId);

    // безопасность: пациент может увидеть запись только если appointment.patient.id == patientId
    Optional<MedicalRecord> findByAppointmentIdAndAppointmentPatientId(Long appointmentId, Long patientId);
}
