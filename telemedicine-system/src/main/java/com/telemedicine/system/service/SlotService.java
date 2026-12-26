package com.telemedicine.system.service;

import com.telemedicine.system.dto.SlotForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.DoctorSlot;
import com.telemedicine.system.repository.AppointmentRepository;
import com.telemedicine.system.repository.DoctorSlotRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SlotService {

    private final DoctorSlotRepository slotRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorService doctorService;

    /** Слот вместе с признаком занятости: для расписания врача. */
    public record SlotView(DoctorSlot slot, boolean busy) {
    }

    /** Делит рабочее время на слоты. Прошедшие и пересекающиеся с уже созданными пропускает. */
    @Transactional
    public int publish(Long doctorUserId, SlotForm form) {
        // Без блокировки два одновременных запроса не увидят слоты друг друга и создадут пересечения
        Doctor doctor = doctorService.getForUpdate(doctorUserId);
        Duration step = Duration.ofMinutes(form.getDurationMinutes());
        LocalDateTime now = LocalDateTime.now();
        int created = 0;
        for (int day = 0; day < form.getDays(); day++) {
            LocalDate date = form.getDate().plusDays(day);
            LocalDateTime dayEnd = date.atTime(form.getTo());
            List<DoctorSlot> existing = slotRepository.findByDoctorIdAndStartTimeBeforeAndEndTimeAfter(
                    doctor.getId(), dayEnd, date.atTime(form.getFrom()));
            LocalDateTime start = date.atTime(form.getFrom());
            while (!start.plus(step).isAfter(dayEnd)) {
                LocalDateTime from = start;
                LocalDateTime to = start.plus(step);
                boolean overlaps = existing.stream()
                        .anyMatch(s -> s.getStartTime().isBefore(to) && s.getEndTime().isAfter(from));
                if (from.isAfter(now) && !overlaps) {
                    slotRepository.save(new DoctorSlot(doctor, from, to));
                    created++;
                }
                start = to;
            }
        }
        if (created == 0) {
            throw new BusinessException("Новых слотов нет: это время уже прошло или занято другими слотами");
        }
        return created;
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<DoctorSlot>> findFreeByDate(Long doctorId) {
        return slotRepository.findFree(doctorId, LocalDateTime.now()).stream()
                .collect(Collectors.groupingBy(s -> s.getStartTime().toLocalDate(), TreeMap::new, Collectors.toList()));
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<SlotView>> findSchedule(Long doctorUserId) {
        Long doctorId = doctorService.getByUserId(doctorUserId).getId();
        Set<Long> busy = new HashSet<>(appointmentRepository.findBusySlotIds(doctorId));
        return slotRepository.findByDoctorIdAndStartTimeAfterOrderByStartTime(doctorId, LocalDateTime.now()).stream()
                .map(slot -> new SlotView(slot, busy.contains(slot.getId())))
                .collect(Collectors.groupingBy(v -> v.slot().getStartTime().toLocalDate(), TreeMap::new, Collectors.toList()));
    }

    @Transactional
    public void delete(Long doctorUserId, Long slotId) {
        Doctor doctor = doctorService.getByUserId(doctorUserId);
        slotRepository.findByIdForUpdate(slotId);
        DoctorSlot slot = slotRepository.findByIdAndDoctorId(slotId, doctor.getId())
                .orElseThrow(() -> new NotFoundException("Слот не найден"));
        if (appointmentRepository.existsBySlotIdAndStatusNot(slotId, AppointmentStatus.CANCELLED)) {
            throw new BusinessException("На это время уже записан пациент: сначала отмените запись");
        }
        slotRepository.delete(slot);
    }
}
