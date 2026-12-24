package com.telemedicine.system.repository;

import com.telemedicine.system.model.Prescription;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    @EntityGraph(attributePaths = "medicine")
    List<Prescription> findByAppointmentIdOrderById(Long appointmentId);

    @EntityGraph(attributePaths = {"medicine", "appointment.doctor.user", "appointment.doctor.specialty"})
    List<Prescription> findByAppointmentPatientIdOrderByCreatedAtDesc(Long patientId);

    Optional<Prescription> findByIdAndAppointmentId(Long id, Long appointmentId);

    @Query("select distinct p.medicine.id from Prescription p where p.appointment.patient.id = :patientId")
    List<Long> findPrescribedMedicineIds(Long patientId);
}
