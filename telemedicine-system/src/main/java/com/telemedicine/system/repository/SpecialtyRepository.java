package com.telemedicine.system.repository;

import com.telemedicine.system.model.Specialty;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpecialtyRepository extends JpaRepository<Specialty, Long> {

    List<Specialty> findAllByOrderByName();

    boolean existsByNameIgnoreCase(String name);
}
