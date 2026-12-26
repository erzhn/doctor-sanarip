package com.telemedicine.system.repository;

import com.telemedicine.system.model.DoctorSlot;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DoctorSlotRepository extends JpaRepository<DoctorSlot, Long> {

    /** Блокирует слот до конца транзакции, чтобы его не заняли двое сразу. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from DoctorSlot s where s.id = :id")
    Optional<DoctorSlot> findByIdForUpdate(Long id);

    /** Блокирует всё расписание врача: перед удалением его учётной записи. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from DoctorSlot s where s.doctor.user.id = :userId order by s.id")
    List<DoctorSlot> lockAllOfDoctor(Long userId);

    @Modifying
    @Query("delete from DoctorSlot s where s.doctor.id = :doctorId")
    void deleteByDoctorId(Long doctorId);

    @Query("""
            select s from DoctorSlot s
            where s.doctor.id = :doctorId and s.startTime > :after
              and not exists (select 1 from Appointment a where a.slot = s and a.status <> CANCELLED)
            order by s.startTime
            """)
    List<DoctorSlot> findFree(Long doctorId, LocalDateTime after);

    List<DoctorSlot> findByDoctorIdAndStartTimeAfterOrderByStartTime(Long doctorId, LocalDateTime after);

    List<DoctorSlot> findByDoctorIdAndStartTimeBeforeAndEndTimeAfter(Long doctorId, LocalDateTime before, LocalDateTime after);

    Optional<DoctorSlot> findByIdAndDoctorId(Long id, Long doctorId);
}
