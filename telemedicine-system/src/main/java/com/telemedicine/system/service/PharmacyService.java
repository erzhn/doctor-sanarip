package com.telemedicine.system.service;

import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Medicine;
import com.telemedicine.system.model.MedicineOrder;
import com.telemedicine.system.model.OrderStatus;
import com.telemedicine.system.model.Prescription;
import com.telemedicine.system.repository.MedicineRepository;
import com.telemedicine.system.repository.OrderRepository;
import com.telemedicine.system.repository.PrescriptionRepository;
import com.telemedicine.system.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PharmacyService {

    private final MedicineRepository medicineRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    /** @param maxQuantity сколько упаковок можно заказать: для рецептурных лекарств зависит от рецепта */
    public record CartLine(Medicine medicine, int quantity, int maxQuantity, BigDecimal sum) {
    }

    @Transactional(readOnly = true)
    public List<Medicine> findCatalog() {
        return medicineRepository.findByActiveTrueOrderByName();
    }

    /** Сколько упаковок каждого лекарства пациент ещё может заказать по действующим рецептам. */
    @Transactional(readOnly = true)
    public Map<Long, Integer> findPrescribedQuantities(Long patientId) {
        return prescriptionRepository.findUsable(patientId, LocalDate.now()).stream()
                .collect(Collectors.groupingBy(p -> p.getMedicine().getId(), Collectors.summingInt(Prescription::getRemaining)));
    }

    @Transactional(readOnly = true)
    public void requireAvailable(Long patientId, Long medicineId, int quantity) {
        Medicine medicine = getActive(medicineId);
        if (medicine.isPrescriptionRequired()) {
            requirePrescribed(medicine, quantity, findPrescribedQuantities(patientId).getOrDefault(medicineId, 0));
        }
    }

    @Transactional(readOnly = true)
    public List<CartLine> findCartLines(Long patientId, Map<Long, Integer> quantities) {
        Map<Long, Integer> prescribed = findPrescribedQuantities(patientId);
        Map<Long, Medicine> medicines = medicineRepository.findAllById(quantities.keySet()).stream()
                .collect(Collectors.toMap(Medicine::getId, m -> m));
        return quantities.entrySet().stream()
                .filter(entry -> medicines.containsKey(entry.getKey()))
                .map(entry -> {
                    Medicine medicine = medicines.get(entry.getKey());
                    int max = medicine.isPrescriptionRequired()
                            ? Math.min(Cart.MAX_QUANTITY, prescribed.getOrDefault(medicine.getId(), 0)) : Cart.MAX_QUANTITY;
                    return new CartLine(medicine, entry.getValue(), max,
                            medicine.getPrice().multiply(BigDecimal.valueOf(entry.getValue())));
                })
                .toList();
    }

    /**
     * Наличие рецепта проверяется ещё раз при оформлении: корзина могла устареть.
     * Заказы одного пациента оформляются по очереди, чтобы не заказать по рецепту лишнего.
     */
    @Transactional
    public MedicineOrder placeOrder(Long patientId, Map<Long, Integer> quantities) {
        if (quantities.isEmpty()) {
            throw new BusinessException("Корзина пуста");
        }
        MedicineOrder order = new MedicineOrder();
        order.setPatient(userRepository.findByIdForUpdate(patientId)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден")));
        List<Prescription> prescriptions = prescriptionRepository.findUsable(patientId, LocalDate.now());
        quantities.forEach((medicineId, quantity) -> {
            Medicine medicine = getActive(medicineId);
            if (medicine.isPrescriptionRequired()) {
                addPrescribed(order, medicine, quantity, prescriptions);
            } else {
                order.addItem(medicine, quantity, null);
            }
        });
        return orderRepository.save(order);
    }

    /** Рецептов на одно лекарство может быть несколько: сначала расходуется тот, что истекает раньше. */
    private static void addPrescribed(MedicineOrder order, Medicine medicine, int quantity, List<Prescription> prescriptions) {
        List<Prescription> suitable = prescriptions.stream()
                .filter(p -> p.getMedicine().getId().equals(medicine.getId())).toList();
        requirePrescribed(medicine, quantity, suitable.stream().mapToInt(Prescription::getRemaining).sum());
        int left = quantity;
        for (Prescription prescription : suitable) {
            int part = Math.min(left, prescription.getRemaining());
            if (part > 0) {
                order.addItem(medicine, part, prescription);
                left -= part;
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<MedicineOrder> findOrders(Long patientId, int page) {
        return withItems(Pages.load(page, p -> orderRepository.findByPatientIdOrderByCreatedAtDescIdDesc(patientId, p)));
    }

    @Transactional(readOnly = true)
    public Page<MedicineOrder> findAllOrders(int page) {
        return withItems(Pages.load(page, orderRepository::findAllByOrderByCreatedAtDescIdDesc));
    }

    private Page<MedicineOrder> withItems(Page<MedicineOrder> orders) {
        if (!orders.isEmpty()) {
            orderRepository.fetchItems(orders.getContent());
        }
        return orders;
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

    private Medicine getActive(Long medicineId) {
        return medicineRepository.findById(medicineId)
                .filter(Medicine::isActive)
                .orElseThrow(() -> new BusinessException("Лекарство снято с продажи"));
    }

    private static void requirePrescribed(Medicine medicine, int quantity, int prescribed) {
        if (prescribed == 0) {
            throw new BusinessException("«%s» отпускается только по рецепту врача: действующего рецепта нет или он уже использован"
                    .formatted(medicine.getName()));
        }
        if (quantity > prescribed) {
            throw new BusinessException("«%s»: по рецепту можно заказать не больше %d уп.".formatted(medicine.getName(), prescribed));
        }
    }

    private static NotFoundException orderNotFound() {
        return new NotFoundException("Заказ не найден");
    }
}
