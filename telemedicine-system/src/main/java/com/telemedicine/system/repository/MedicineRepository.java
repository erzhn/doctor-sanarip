package com.telemedicine.system.repository;

import com.telemedicine.system.model.Medicine;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {

    List<Medicine> findAllByOrderByName();

    List<Medicine> findByActiveTrueOrderByName();

    boolean existsByNameIgnoreCase(String name);
}
