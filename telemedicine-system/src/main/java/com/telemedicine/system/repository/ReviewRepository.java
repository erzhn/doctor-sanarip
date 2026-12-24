package com.telemedicine.system.repository;

import com.telemedicine.system.model.Review;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByDoctorIdOrderByCreatedAtDesc(Long doctorId);

    Optional<Review> findByAppointmentId(Long appointmentId);

    boolean existsByAppointmentId(Long appointmentId);

    long countByDoctorId(Long doctorId);

    @Query("select avg(r.rating) from Review r where r.doctor.id = :doctorId")
    double averageRating(Long doctorId);
}
