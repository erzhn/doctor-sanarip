package com.telemedicine.system.repository;

import com.telemedicine.system.model.MedicalRecord;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {

    Optional<MedicalRecord> findByAppointmentId(Long appointmentId);

    @EntityGraph(attributePaths = {"appointment.doctor.user", "appointment.doctor.specialty"})
    List<MedicalRecord> findByAppointmentPatientIdOrderByCreatedAtDesc(Long patientId);
}
