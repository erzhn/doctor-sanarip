package com.telemedicine.system.repository;

import com.telemedicine.system.model.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    List<Appointment> findByPatientIdOrderByDateTimeDesc(Long patientId);

    List<Appointment> findByDoctorIdOrderByDateTimeDesc(Long doctorId);

    boolean existsByIdAndPatientId(Long id, Long patientId);

    boolean existsByIdAndDoctorId(Long id, Long doctorId);
}
