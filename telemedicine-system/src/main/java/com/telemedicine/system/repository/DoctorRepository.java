package com.telemedicine.system.repository;

import com.telemedicine.system.model.Doctor;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    @EntityGraph(attributePaths = {"user", "specialty"})
    Optional<Doctor> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "specialty"})
    Optional<Doctor> findByIdAndApprovedTrueAndUserEnabledTrue(Long id);

    @EntityGraph(attributePaths = {"user", "specialty"})
    List<Doctor> findAllByOrderById();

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
