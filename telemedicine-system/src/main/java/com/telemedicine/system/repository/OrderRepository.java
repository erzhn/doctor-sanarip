package com.telemedicine.system.repository;

import com.telemedicine.system.model.MedicineOrder;
import com.telemedicine.system.model.OrderStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<MedicineOrder, Long> {

    @EntityGraph(attributePaths = "patient")
    Page<MedicineOrder> findByPatientIdOrderByCreatedAtDescIdDesc(Long patientId, Pageable pageable);

    Optional<MedicineOrder> findByIdAndPatientId(Long id, Long patientId);

    @EntityGraph(attributePaths = "patient")
    Page<MedicineOrder> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    /** Загружает состав заказов страницы. Вместе с заказами нельзя: база делила бы на страницы позиции, а не заказы. */
    @Query("select distinct o from MedicineOrder o join fetch o.items i join fetch i.medicine where o in :orders")
    List<MedicineOrder> fetchItems(Collection<MedicineOrder> orders);

    boolean existsByPatientId(Long patientId);

    long countByStatus(OrderStatus status);
}
