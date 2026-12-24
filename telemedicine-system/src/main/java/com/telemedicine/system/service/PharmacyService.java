package com.telemedicine.system.service;

import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Medicine;
import com.telemedicine.system.model.MedicineOrder;
import com.telemedicine.system.model.OrderStatus;
import com.telemedicine.system.repository.MedicineRepository;
import com.telemedicine.system.repository.OrderRepository;
import com.telemedicine.system.repository.PrescriptionRepository;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PharmacyService {

    private final MedicineRepository medicineRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final OrderRepository orderRepository;
    private final UserService userService;
    private final NotificationService notificationService;

    public record CartLine(Medicine medicine, int quantity, BigDecimal sum) {
    }

    @Transactional(readOnly = true)
    public List<Medicine> findCatalog() {
        return medicineRepository.findByActiveTrueOrderByName();
    }

    /** Лекарства, на которые у пациента есть рецепт. */
    @Transactional(readOnly = true)
    public Set<Long> findPrescribedIds(Long patientId) {
        return new HashSet<>(prescriptionRepository.findPrescribedMedicineIds(patientId));
    }

    @Transactional(readOnly = true)
    public void requireAvailable(Long patientId, Long medicineId) {
        getAvailable(medicineId, findPrescribedIds(patientId));
    }

    @Transactional(readOnly = true)
    public List<CartLine> findCartLines(Map<Long, Integer> quantities) {
        Map<Long, Medicine> medicines = medicineRepository.findAllById(quantities.keySet()).stream()
                .collect(Collectors.toMap(Medicine::getId, m -> m));
        return quantities.entrySet().stream()
                .filter(entry -> medicines.containsKey(entry.getKey()))
                .map(entry -> {
                    Medicine medicine = medicines.get(entry.getKey());
                    return new CartLine(medicine, entry.getValue(),
                            medicine.getPrice().multiply(BigDecimal.valueOf(entry.getValue())));
                })
                .toList();
    }

    /** Наличие рецепта проверяется ещё раз при оформлении: корзина могла устареть. */
    @Transactional
    public MedicineOrder placeOrder(Long patientId, Map<Long, Integer> quantities) {
        if (quantities.isEmpty()) {
            throw new BusinessException("Корзина пуста");
        }
        Set<Long> prescribed = findPrescribedIds(patientId);
        MedicineOrder order = new MedicineOrder();
        order.setPatient(userService.getById(patientId));
        quantities.forEach((medicineId, quantity) -> order.addItem(getAvailable(medicineId, prescribed), quantity));
        return orderRepository.save(order);
    }

    @Transactional(readOnly = true)
    public List<MedicineOrder> findOrders(Long patientId) {
        return orderRepository.findByPatientIdOrderByCreatedAtDesc(patientId);
    }

    @Transactional(readOnly = true)
    public List<MedicineOrder> findAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public void cancelByPatient(Long patientId, Long orderId) {
        MedicineOrder order = orderRepository.findByIdAndPatientId(orderId, patientId)
                .orElseThrow(PharmacyService::orderNotFound);
        if (order.getStatus() != OrderStatus.NEW) {
            throw new BusinessException("Заказ уже собирают, отменить его нельзя");
        }
        order.setStatus(OrderStatus.CANCELLED);
    }

    @Transactional
    public void advance(Long orderId) {
        MedicineOrder order = orderRepository.findById(orderId).orElseThrow(PharmacyService::orderNotFound);
        if (order.getStatus().next() == null) {
            throw new BusinessException("Заказ уже закрыт");
        }
        changeStatus(order, order.getStatus().next());
    }

    @Transactional
    public void cancelByAdmin(Long orderId) {
        MedicineOrder order = orderRepository.findById(orderId).orElseThrow(PharmacyService::orderNotFound);
        if (order.getStatus().next() == null) {
            throw new BusinessException("Заказ уже закрыт");
        }
        changeStatus(order, OrderStatus.CANCELLED);
    }

    private void changeStatus(MedicineOrder order, OrderStatus status) {
        order.setStatus(status);
        notificationService.send(order.getPatient(), "Заказ №" + order.getId(),
                "Новый статус: " + status.getTitle(), "/patient/orders");
    }

    private Medicine getAvailable(Long medicineId, Set<Long> prescribed) {
        Medicine medicine = medicineRepository.findById(medicineId)
                .filter(Medicine::isActive)
                .orElseThrow(() -> new BusinessException("Лекарство снято с продажи"));
        if (medicine.isPrescriptionRequired() && !prescribed.contains(medicineId)) {
            throw new BusinessException("«%s» отпускается только по рецепту врача".formatted(medicine.getName()));
        }
        return medicine;
    }

    private static NotFoundException orderNotFound() {
        return new NotFoundException("Заказ не найден");
    }
}
