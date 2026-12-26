package com.telemedicine.system.repository;

import com.telemedicine.system.model.Prescription;
import java.time.LocalDate;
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

    /** Рецепты, по которым ещё можно заказать лекарство. Первым идёт тот, что истекает раньше. */
    @EntityGraph(attributePaths = "medicine")
    @Query("""
            select p from Prescription p
            where p.appointment.patient.id = :patientId and p.validUntil >= :today and p.remaining > 0
            order by p.validUntil, p.id
            """)
    List<Prescription> findUsable(Long patientId, LocalDate today);
}
