package com.telemedicine.system.repository;

import com.telemedicine.system.model.MedicineOrder;
import com.telemedicine.system.model.OrderStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<MedicineOrder, Long> {

    @EntityGraph(attributePaths = {"items.medicine", "patient"})
    List<MedicineOrder> findByPatientIdOrderByCreatedAtDesc(Long patientId);

    Optional<MedicineOrder> findByIdAndPatientId(Long id, Long patientId);

    @EntityGraph(attributePaths = {"items.medicine", "patient"})
    List<MedicineOrder> findAllByOrderByCreatedAtDesc();

    long countByStatus(OrderStatus status);
}
