package com.telemedicine.system.repository;

import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @EntityGraph(attributePaths = {"patient", "doctor.user", "doctor.specialty"})
    List<Appointment> findByPatientIdOrderByDateTimeDesc(Long patientId);

    @EntityGraph(attributePaths = {"patient", "doctor.user", "doctor.specialty"})
    List<Appointment> findByDoctorUserIdOrderByDateTimeDesc(Long doctorUserId);

    @EntityGraph(attributePaths = {"patient", "doctor.user", "doctor.specialty"})
    Optional<Appointment> findByIdAndPatientId(Long id, Long patientId);

    @EntityGraph(attributePaths = {"patient", "doctor.user", "doctor.specialty"})
    Optional<Appointment> findByIdAndDoctorUserId(Long id, Long doctorUserId);

    /** Запись видна только двум её участникам. */
    @EntityGraph(attributePaths = {"patient", "doctor.user", "doctor.specialty"})
    @Query("select a from Appointment a where a.id = :id and (a.patient.id = :userId or a.doctor.user.id = :userId)")
    Optional<Appointment> findForParticipant(Long id, Long userId);

    @EntityGraph(attributePaths = {"patient", "doctor.user", "doctor.specialty"})
    List<Appointment> findAllByOrderByDateTimeDesc(Pageable pageable);

    long countByPatientIdAndStatusInAndDateTimeAfter(Long patientId, Collection<AppointmentStatus> statuses, LocalDateTime dateTime);

    /** Участвовал ли пользователь хотя бы в одной записи, как пациент или как врач. */
    @Query("select count(a) > 0 from Appointment a where a.patient.id = :userId or a.doctor.user.id = :userId")
    boolean existsByParticipant(Long userId);

    boolean existsBySlotIdAndStatusNot(Long slotId, AppointmentStatus status);

    /** Есть ли у пациента запись, которая пересекается с интервалом. exceptId: переносимая запись или 0. */
    @Query("""
            select count(a) > 0 from Appointment a
            where a.patient.id = :patientId and a.id <> :exceptId and a.status in :statuses
              and a.slot.startTime < :end and a.slot.endTime > :start
            """)
    boolean existsOverlapping(Long patientId, LocalDateTime start, LocalDateTime end,
                              Collection<AppointmentStatus> statuses, long exceptId);

    @EntityGraph(attributePaths = {"patient", "doctor.user"})
    List<Appointment> findByDoctorUserIdAndStatusIn(Long doctorUserId, Collection<AppointmentStatus> statuses);

    @EntityGraph(attributePaths = {"patient", "doctor.user"})
    List<Appointment> findByStatusAndDateTimeBefore(AppointmentStatus status, LocalDateTime dateTime);

    @Query("select a.slot.id from Appointment a where a.doctor.id = :doctorId and a.status <> CANCELLED and a.slot is not null")
    List<Long> findBusySlotIds(Long doctorId);

    @Query("select a.dateTime from Appointment a where a.dateTime >= :from and a.dateTime < :to and a.status <> CANCELLED")
    List<LocalDateTime> findDatesBetween(LocalDateTime from, LocalDateTime to);

    long countByStatus(AppointmentStatus status);
}
