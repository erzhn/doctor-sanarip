package com.telemedicine.system.repository;

import com.telemedicine.system.model.Doctor;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    @EntityGraph(attributePaths = {"user", "specialty"})
    Optional<Doctor> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "specialty"})
    Optional<Doctor> findByIdAndApprovedTrueAndUserEnabledTrue(Long id);

    /** Блокирует врача до конца транзакции: для изменения расписания и блокировки учётной записи. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.user.id = :userId")
    Optional<Doctor> findByUserIdForUpdate(Long userId);

    /** Не даёт изменить врача, пока к нему записываются. Сами записи друг другу не мешают. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select d from Doctor d where d.id = :id")
    Optional<Doctor> findByIdForShare(Long id);

    @EntityGraph(attributePaths = {"user", "specialty"})
    List<Doctor> findByUserIdIn(Collection<Long> userIds);

    boolean existsBySpecialtyId(Long specialtyId);

    /** Поиск по ФИО и специальности. Пустая строка и 0 означают «без фильтра». */
    @EntityGraph(attributePaths = {"user", "specialty"})
    @Query("""
            select d from Doctor d
            where d.approved = true and d.user.enabled = true
              and (:text = '' or locate(:text, lower(d.user.fullName)) > 0
                              or locate(:text, lower(d.specialty.name)) > 0)
              and (:specialtyId = 0 or d.specialty.id = :specialtyId)
              and d.rating >= :minRating
            """)
    List<Doctor> search(String text, long specialtyId, BigDecimal minRating, Sort sort);
}
